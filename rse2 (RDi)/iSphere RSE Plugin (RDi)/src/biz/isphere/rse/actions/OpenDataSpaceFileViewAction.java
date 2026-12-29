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
import org.eclipse.ui.IViewActionDelegate;
import org.eclipse.ui.IViewPart;

import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.dataspacefileeditor.DataSpaceFileEditor;

/**
 * Action "Open PC File..." of the menu of the Remote Systems view. It opens a
 * PC file in a local tab of the Data Space Editor, without a selection and
 * without a connection to the IBM i.
 */
public class OpenDataSpaceFileViewAction implements IViewActionDelegate {

    private IViewPart view;

    public void init(IViewPart view) {
        this.view = view;
    }

    public void run(IAction action) {
        try {
            DataSpaceFileEditor.openFile(view.getSite().getShell(), null);
        } catch (Exception e) {
            ISpherePlugin.logError("*** Could not open data space file ***", e); //$NON-NLS-1$
        }
    }

    public void selectionChanged(IAction action, ISelection selection) {
    }
}
