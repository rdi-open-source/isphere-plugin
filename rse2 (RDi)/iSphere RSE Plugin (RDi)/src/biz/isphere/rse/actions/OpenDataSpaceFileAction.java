/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.rse.actions;

import org.eclipse.jface.action.IAction;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IObjectActionDelegate;
import org.eclipse.ui.IWorkbenchPart;

import com.ibm.etools.iseries.subsystems.qsys.objects.QSYSRemoteObject;

import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.dataspace.file.DataSpaceTarget;
import biz.isphere.core.dataspacefileeditor.DataSpaceFileEditor;
import biz.isphere.core.internal.ISeries;
import biz.isphere.rse.connection.ConnectionManager;

/**
 * Action "iSphere Open PC File..." of user spaces, data areas and libraries in
 * the Remote Systems view. It opens a PC file in a local tab of the Data Space
 * Editor; the selected object proposes the target of "Save As". The IBM i is
 * not accessed.
 */
public class OpenDataSpaceFileAction implements IObjectActionDelegate {

    protected IStructuredSelection structuredSelection;
    protected Shell shell;

    public void run(IAction action) {

        DataSpaceTarget prefill = null;
        if (structuredSelection != null && structuredSelection.getFirstElement() instanceof QSYSRemoteObject) {
            QSYSRemoteObject qsysRemoteObject = (QSYSRemoteObject)structuredSelection.getFirstElement();
            String connectionName = ConnectionManager.getConnectionName(qsysRemoteObject);
            String type = qsysRemoteObject.getType();
            if (ISeries.LIB.equals(type)) {
                prefill = new DataSpaceTarget(connectionName, qsysRemoteObject.getName(), null, null);
            } else {
                prefill = new DataSpaceTarget(connectionName, qsysRemoteObject.getLibrary(), qsysRemoteObject.getName(), type);
            }
        }

        try {
            DataSpaceFileEditor.openFile(shell, prefill);
        } catch (Exception e) {
            ISpherePlugin.logError("*** Could not open data space file ***", e); //$NON-NLS-1$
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
