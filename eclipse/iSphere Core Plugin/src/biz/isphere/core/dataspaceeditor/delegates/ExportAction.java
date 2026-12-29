/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspaceeditor.delegates;

import biz.isphere.core.Messages;

/**
 * Action "Export to PC File..." of the menu "File" of the Data Space Editor.
 */
public class ExportAction extends AbstractEditorAction {

    public static final String ID = "biz.isphere.core.dataspaceeditor.delegates.ExportAction"; //$NON-NLS-1$

    public ExportAction() {
        super(ID);
        setText(Messages.DataSpaceFile_Export_to_PC_File_menu);
    }

    @Override
    public void run() {
        if (isEnabled()) {
            activeEditor.doExport();
        }
    }

    /**
     * Called by the menu manager.
     */
    @Override
    public boolean isEnabled() {
        return hasEditor() && activeEditor.canExport();
    }

    @Override
    public String getText() {
        return Messages.DataSpaceFile_Export_to_PC_File_menu;
    }
}
