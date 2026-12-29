/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.file;

import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Shell;

/**
 * Question with the buttons Yes and No, where No is the default button, for
 * questions, whose answer Yes replaces data.
 * <code>MessageDialog.openQuestion()</code> makes Yes the default.
 */
public final class QuestionDialog {

    private QuestionDialog() {
    }

    /**
     * Opens the question.
     *
     * @param shell - parent shell
     * @param title - title of the dialog
     * @param message - question
     * @return <code>true</code>, if the user pressed Yes
     */
    public static boolean openDefaultNo(Shell shell, String title, String message) {
        MessageDialog dialog = new MessageDialog(shell, title, null, message, MessageDialog.QUESTION,
            new String[] { IDialogConstants.YES_LABEL, IDialogConstants.NO_LABEL }, 1);
        return dialog.open() == 0;
    }
}
