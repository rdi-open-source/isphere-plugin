/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.file;

import java.io.File;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.SubMonitor;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.progress.UIJob;

import com.ibm.as400.access.AS400;

import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.ibmi.contributions.extension.handler.IBMiHostContributionsHandler;
import biz.isphere.core.internal.RemoteObject;

/**
 * Exports user spaces and data areas of the IBM i to PC files. Each object is
 * read completely, before its files are written, so that a canceled export
 * leaves no half written files. An object, that fails, does not stop the
 * others; the errors are listed at the end.
 */
public class ExportDataSpaceJob extends Job {

    private String connectionName;
    private List<RemoteObject> objects;
    private List<File> files;
    private int ccsid;

    public ExportDataSpaceJob(String connectionName, List<RemoteObject> objects, List<File> files, int ccsid) {
        super(Messages.DataSpaceFile_Export_to_PC_File);
        this.connectionName = connectionName;
        this.objects = objects;
        this.files = files;
        this.ccsid = ccsid;
    }

    @Override
    protected IStatus run(IProgressMonitor monitor) {

        final List<String> errors = new ArrayList<String>();
        int exported = 0;
        boolean canceled = false;

        SubMonitor progress = SubMonitor.convert(monitor, Messages.DataSpaceFile_Export_to_PC_File, objects.size() * 100);
        try {

            AS400 system = IBMiHostContributionsHandler.getSystem(connectionName);
            if (system == null) {
                errors.add(Messages.bind(Messages.Failed_to_get_connection_A_colon, connectionName));
            } else {
                DataSpaceTransfer transfer = new DataSpaceTransfer(system);
                for (int i = 0; i < objects.size(); i++) {
                    if (progress.isCanceled()) {
                        canceled = true;
                        break;
                    }
                    RemoteObject object = objects.get(i);
                    String objectText = object.getQualifiedObject();
                    progress.subTask(Messages.bind(Messages.DataSpaceFile_Exporting_A, objectText));
                    try {
                        DataSpaceFile dataSpaceFile = transfer.read(object.getLibrary(), object.getName(), object.getObjectType(), ccsid,
                            progress.newChild(100));
                        DataSpaceFile.write(files.get(i), dataSpaceFile.getBytes(), dataSpaceFile.createExportProperties(getExportBy(), new Date()),
                            getComment(object));
                        exported++;
                    } catch (InterruptedException e) {
                        canceled = true;
                        break;
                    } catch (Throwable e) {
                        if (!(e instanceof DataSpaceTransferException)) {
                            ISpherePlugin.logError("Failed to export " + objectText, e); //$NON-NLS-1$
                        }
                        errors.add(Messages.bind(Messages.DataSpaceFile_Error_A_B, objectText, DataSpaceFileMessages.getMessage(e)));
                    }
                }
            }

        } finally {
            monitor.done();
        }

        if (canceled) {
            if (!errors.isEmpty()) {
                showResult(exported, errors);
            }
            return Status.CANCEL_STATUS;
        }

        showResult(exported, errors);

        return Status.OK_STATUS;
    }

    /**
     * Returns the value of key <code>export.by</code>.
     *
     * @return name and version of iSphere
     */
    public static String getExportBy() {
        return "iSphere " + ISpherePlugin.getDefault().getVersion(); //$NON-NLS-1$
    }

    private String getComment(RemoteObject object) {
        return "iSphere export of " + object.getLibrary() + "/" + object.getName() + " (" + object.getObjectType() + ")"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    private void showResult(final int exported, final List<String> errors) {

        new UIJob(Messages.DataSpaceFile_Export_to_PC_File) {
            @Override
            public IStatus runInUIThread(IProgressMonitor monitor) {
                Shell shell = Display.getCurrent().getActiveShell();
                if (errors.isEmpty()) {
                    MessageDialog.openInformation(shell, Messages.DataSpaceFile_Export_to_PC_File,
                        Messages.bind(Messages.DataSpaceFile_Exported_A, Integer.toString(exported)));
                } else {
                    StringBuilder list = new StringBuilder();
                    for (String error : errors) {
                        if (list.length() > 0) {
                            list.append("\n"); //$NON-NLS-1$
                        }
                        list.append(error);
                    }
                    MessageDialog.openError(shell, Messages.E_R_R_O_R, Messages.bind(Messages.DataSpaceFile_Export_errors_A, list.toString()));
                }
                return Status.OK_STATUS;
            }
        }.schedule();
    }
}
