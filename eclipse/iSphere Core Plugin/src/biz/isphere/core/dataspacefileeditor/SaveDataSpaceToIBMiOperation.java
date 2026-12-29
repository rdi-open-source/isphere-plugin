/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspacefileeditor;

import java.lang.reflect.InvocationTargetException;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.SubMonitor;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.jface.operation.IRunnableWithProgress;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IEditorInput;
import org.eclipse.ui.IEditorReference;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;

import com.ibm.as400.access.AS400;

import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.dataspace.file.DataSpaceFileMessages;
import biz.isphere.core.dataspace.file.DataSpaceTarget;
import biz.isphere.core.dataspace.file.DataSpaceTransfer;
import biz.isphere.core.dataspace.file.DataSpaceTransferException;
import biz.isphere.core.dataspace.file.QuestionDialog;
import biz.isphere.core.dataspaceeditor.DataAreaEditorInput;
import biz.isphere.core.dataspaceeditor.UserSpaceEditorInput;
import biz.isphere.core.ibmi.contributions.extension.handler.IBMiHostContributionsHandler;
import biz.isphere.core.internal.IEditor;
import biz.isphere.core.objecteditor.AbstractObjectEditorInput;

/**
 * Saves the content of a data space file editor to an object of the IBM i:
 * queries the target, checks it, asks the user to confirm a replace and writes
 * the content. Both steps, that access the IBM i, run in a modal progress
 * dialog, so that the caller knows the result.
 */
public class SaveDataSpaceToIBMiOperation {

    private static final int USER_SPACE_PAGE_SIZE = 4096;

    private Shell shell;
    private DataSpaceFile content;
    private String sourceName;
    private DataSpaceTarget target;

    private boolean isPcFileUnsaved;

    private AS400 system;
    private int systemCcsid;

    public SaveDataSpaceToIBMiOperation(Shell shell, DataSpaceFile content, String sourceName, DataSpaceTarget target) {
        this.shell = shell;
        this.content = content;
        this.sourceName = sourceName;
        this.target = target;
    }

    /**
     * Tells the operation, that the PC file of the tab has unsaved changes, so
     * that the message after saving says, that the PC file is unchanged.
     *
     * @param isPcFileUnsaved - <code>true</code>, if the PC file is not saved
     */
    public void setPcFileUnsaved(boolean isPcFileUnsaved) {
        this.isPcFileUnsaved = isPcFileUnsaved;
    }

    /**
     * Runs the operation.
     *
     * @return <code>true</code>, if the content was saved
     */
    public boolean run() {

        if (!queryTarget()) {
            return false;
        }

        try {
            DataSpaceTransfer.checkCompatibility(target, content);
        } catch (DataSpaceTransferException e) {
            showError(DataSpaceFileMessages.getMessage(e));
            return false;
        }

        AbstractObjectEditorInput openEditorInput = findOpenEditor();
        if (openEditorInput != null && IEditor.EDIT.equals(openEditorInput.getMode())) {
            showError(Messages.bind(Messages.DataSpaceFile_Close_editor_of_A_first, target.getQualifiedName()));
            return false;
        }

        if (target.exists() && !confirmReplace()) {
            return false;
        }

        if (!writeContent()) {
            return false;
        }

        if (!target.exists()) {
            IBMiHostContributionsHandler.objectCreated(target.getConnectionName(), target.getLibrary(), target.getName(), target.getObjectType());
        }

        StringBuilder message = new StringBuilder(Messages.bind(Messages.DataSpaceFile_Saved_to_A, target.toString()));
        if (openEditorInput != null) {
            message.append("\n\n"); //$NON-NLS-1$
            message.append(Messages.bind(Messages.DataSpaceFile_Editor_of_A_shows_old_content, target.getQualifiedName()));
        }
        if (isPcFileUnsaved) {
            message.append("\n\n"); //$NON-NLS-1$
            message.append(Messages.DataSpaceFile_PC_file_not_saved);
        }
        showInformation(message.toString());

        return true;
    }

    private boolean queryTarget() {

        IRunnableWithProgress query = new IRunnableWithProgress() {
            public void run(IProgressMonitor monitor) throws InvocationTargetException, InterruptedException {
                monitor.beginTask(Messages.bind(Messages.DataSpaceFile_Querying_A, target.toString()), IProgressMonitor.UNKNOWN);
                try {
                    String connectionName = target.getConnectionName();
                    if (!IBMiHostContributionsHandler.isConnected(connectionName)) {
                        IBMiHostContributionsHandler.connect(connectionName);
                    }
                    system = IBMiHostContributionsHandler.getSystem(connectionName);
                    if (system == null) {
                        throw new Exception(Messages.bind(Messages.Failed_to_get_connection_A_colon, connectionName));
                    }
                    systemCcsid = system.getCcsid();
                    new DataSpaceTransfer(system).query(target);
                } catch (Exception e) {
                    if (monitor.isCanceled()) {
                        throw new InterruptedException();
                    }
                    throw new InvocationTargetException(e);
                } finally {
                    monitor.done();
                }
                /*
                 * The query cannot be interrupted. When the user pressed Cancel
                 * meanwhile, ProgressMonitorDialog.run() returns normally
                 * (tested 2026-12-29), so the cancel is checked here.
                 */
                if (monitor.isCanceled()) {
                    throw new InterruptedException();
                }
            }
        };

        return runInProgressDialog(query);
    }

    private boolean confirmReplace() {

        StringBuilder message = new StringBuilder();
        message.append(Messages.bind(Messages.DataSpaceFile_Replace_A_B_C_with_D_E, new Object[] { target.getQualifiedName(), getTargetTypeText(),
            Integer.toString(getTargetByteLength()), Integer.toString(content.getBytes().length), sourceName }));

        if (DataSpaceFile.TYPE_USER_SPACE.equals(content.getObjectType()) && content.getBytes().length % USER_SPACE_PAGE_SIZE != 0) {
            message.append("\n\n"); //$NON-NLS-1$
            message.append(Messages.DataSpaceFile_User_space_length_rounded);
        }

        if (hasTextFields() && content.getCcsid() != systemCcsid) {
            message.append("\n\n"); //$NON-NLS-1$
            message
                .append(Messages.bind(Messages.DataSpaceFile_CCSID_differs_A_B, Integer.toString(content.getCcsid()), Integer.toString(systemCcsid)));
        }

        return QuestionDialog.openDefaultNo(shell, Messages.DataSpaceFile_Save_to_IBM_i, message.toString());
    }

    private boolean writeContent() {

        IRunnableWithProgress write = new IRunnableWithProgress() {
            public void run(IProgressMonitor monitor) throws InvocationTargetException, InterruptedException {
                /*
                 * DataSpaceTransfer calls beginTask() on the monitor it gets. A
                 * child of a SubMonitor keeps the task name of the dialog
                 * (tested 2026-12-29); the monitor of the dialog would show
                 * "Operation in progress..." instead.
                 */
                SubMonitor progress = SubMonitor.convert(monitor, Messages.bind(Messages.DataSpaceFile_Saving_to_A, target.toString()), 100);
                try {
                    new DataSpaceTransfer(system).write(target, content, progress.newChild(100));
                } catch (InterruptedException e) {
                    throw e;
                } catch (Exception e) {
                    throw new InvocationTargetException(e);
                } finally {
                    monitor.done();
                }
            }
        };

        return runInProgressDialog(write);
    }

    private boolean runInProgressDialog(IRunnableWithProgress runnable) {
        try {
            new ProgressMonitorDialog(shell).run(true, true, runnable);
            return true;
        } catch (InterruptedException e) {
            return false;
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            if (!(cause instanceof DataSpaceTransferException)) {
                ISpherePlugin.logError("Failed to save data space file to " + target, cause); //$NON-NLS-1$
            }
            showError(DataSpaceFileMessages.getMessage(cause));
            return false;
        }
    }

    /**
     * Returns the editor input of an editor of the target object, that is open
     * in any window.
     *
     * @return editor input or <code>null</code>
     */
    private AbstractObjectEditorInput findOpenEditor() {

        for (IWorkbenchWindow window : PlatformUI.getWorkbench().getWorkbenchWindows()) {
            for (IWorkbenchPage page : window.getPages()) {
                for (IEditorReference reference : page.getEditorReferences()) {
                    try {
                        IEditorInput input = reference.getEditorInput();
                        if (isEditorOfTarget(input)) {
                            return (AbstractObjectEditorInput)input;
                        }
                    } catch (PartInitException e) {
                        // editor cannot be restored, ignore it
                    }
                }
            }
        }

        return null;
    }

    private boolean isEditorOfTarget(IEditorInput input) {

        boolean isUserSpace = DataSpaceFile.TYPE_USER_SPACE.equals(target.getObjectType());
        if (isUserSpace && !(input instanceof UserSpaceEditorInput)) {
            return false;
        }
        if (!isUserSpace && !(input instanceof DataAreaEditorInput)) {
            return false;
        }

        AbstractObjectEditorInput objectInput = (AbstractObjectEditorInput)input;
        return target.getConnectionName().equals(objectInput.getConnection()) && target.getLibrary().equals(objectInput.getObjectLibrary())
            && target.getName().equals(objectInput.getObjectName());
    }

    private String getTargetTypeText() {
        if (target.getDataAreaType() == null) {
            return target.getObjectType();
        }
        return target.getObjectType() + " " + target.getDataAreaType(); //$NON-NLS-1$
    }

    private int getTargetByteLength() {
        if (DataSpaceFile.DATA_AREA_DECIMAL.equals(target.getDataAreaType())) {
            return DataSpaceFile.getPackedByteLength(target.getLength(), target.getDecimalPositions());
        }
        return target.getLength();
    }

    private boolean hasTextFields() {
        return DataSpaceFile.TYPE_USER_SPACE.equals(content.getObjectType()) || DataSpaceFile.DATA_AREA_CHARACTER.equals(content.getDataAreaType());
    }

    private void showError(String message) {
        MessageDialog.openError(shell, Messages.E_R_R_O_R, message);
    }

    private void showInformation(String message) {
        MessageDialog.openInformation(shell, Messages.DataSpaceFile_Save_to_IBM_i, message);
    }
}
