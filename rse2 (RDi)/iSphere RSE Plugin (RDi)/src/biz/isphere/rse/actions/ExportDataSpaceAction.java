/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.rse.actions;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.eclipse.jface.action.IAction;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IObjectActionDelegate;
import org.eclipse.ui.IWorkbenchPart;

import com.ibm.etools.iseries.subsystems.qsys.objects.QSYSRemoteObject;

import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.dataspace.file.DataSpaceExportHandler;
import biz.isphere.core.internal.ISeries;
import biz.isphere.core.internal.RemoteObject;
import biz.isphere.rse.connection.ConnectionManager;

/**
 * Action "iSphere Export to PC File..." of user spaces and data areas in the
 * Remote Systems view. Several objects of one connection are exported into a
 * folder; objects of several connections are refused.
 */
public class ExportDataSpaceAction implements IObjectActionDelegate {

    protected IStructuredSelection structuredSelection;
    protected Shell shell;

    public void run(IAction action) {

        if (structuredSelection == null) {
            return;
        }

        String qualifiedConnectionName = null;
        List<RemoteObject> objects = new ArrayList<RemoteObject>();

        Iterator<?> iter = structuredSelection.iterator();
        while (iter.hasNext()) {
            Object object = iter.next();
            if (object instanceof QSYSRemoteObject) {
                QSYSRemoteObject qsysRemoteObject = (QSYSRemoteObject)object;
                String type = qsysRemoteObject.getType();
                if (ISeries.USRSPC.equals(type) || ISeries.DTAARA.equals(type)) {
                    String connectionName = ConnectionManager.getConnectionName(qsysRemoteObject);
                    if (qualifiedConnectionName == null) {
                        qualifiedConnectionName = connectionName;
                    }
                    if (!qualifiedConnectionName.equals(connectionName)) {
                        MessageDialog.openError(shell, Messages.E_R_R_O_R, Messages.DataSpaceFile_Select_objects_of_one_connection);
                        return;
                    }
                    objects.add(new RemoteObject(connectionName, qsysRemoteObject.getName(), qsysRemoteObject.getLibrary(), type,
                        qsysRemoteObject.getDescription()));
                }
            }
        }

        if (objects.isEmpty()) {
            return;
        }

        try {
            DataSpaceExportHandler.exportObjects(shell, qualifiedConnectionName, objects);
        } catch (Exception e) {
            ISpherePlugin.logError("*** Could not export data space objects ***", e); //$NON-NLS-1$
        }
    }

    public void selectionChanged(IAction action, ISelection selection) {
        if (selection instanceof IStructuredSelection) {
            structuredSelection = ((IStructuredSelection)selection);
        } else {
            structuredSelection = null;
        }
    }

    public void setActivePart(IAction action, IWorkbenchPart workbenchPart) {
        shell = workbenchPart.getSite().getShell();
    }
}
