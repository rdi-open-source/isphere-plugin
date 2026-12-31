/*******************************************************************************
 * Copyright (c) 2012-2015 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspaceeditor.delegates;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;

import biz.isphere.core.Messages;
import biz.isphere.core.dataspace.IDataSpace;
import biz.isphere.core.dataspaceeditor.AbstractDataSpaceEditor;
import biz.isphere.core.dataspaceeditor.StatusLine;

/**
 * Fallback editor delegate, that is used, when the type of the data area is
 * unknown or when the editor could not lock the object, so that it has no
 * content. In the latter case the status line shows, why the object could not
 * be locked.
 */
public class UnsupportedDataAreaEditorDelegate extends AbstractDataSpaceEditorDelegate {

    private Composite editorArea;

    /**
     * Message of the status line, e.g. why the object could not be locked. It
     * stays, because it is the only hint of the empty editor.
     */
    private String statusMessage;

    public UnsupportedDataAreaEditorDelegate(AbstractDataSpaceEditor aDataAreaEditor) {
        super(aDataAreaEditor);
    }

    @Override
    public void createPartControl(Composite aParent) {

        editorArea = createEditorArea(aParent, 1);

        Label info1 = new Label(editorArea, SWT.NONE);
        info1.setText(Messages.DataSpaceEditor_Unsupported_data_area_type);

        IDataSpace dataArea = getWrappedDataSpace();

        Label info2 = new Label(editorArea, SWT.NONE);
        info2.setText(dataArea.toString());

        Composite filler = new Composite(aParent, SWT.NONE);
        GridData fillerLayoutData = new GridData();
        fillerLayoutData.grabExcessHorizontalSpace = true;
        fillerLayoutData.grabExcessVerticalSpace = true;
        fillerLayoutData.horizontalSpan = 2;
        filler.setLayoutData(fillerLayoutData);

    }

    @Override
    public void setStatusMessage(String message) {
        statusMessage = message;
    }

    /**
     * Updates the status line.
     */
    @Override
    public void updateStatusLine() {

        StatusLine statusLine = getStatusLine();
        if (statusLine == null) {
            return;
        }

        statusLine.setShowMode(false);
        statusLine.setShowPosition(false);
        statusLine.setShowValue(false);
        statusLine.setShowMessage(true);

        statusLine.setMessage(statusMessage);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setEnabled(boolean isEnabled) {
        // not required
    }

    @Override
    public void doSave(IProgressMonitor aMonitor) {
    }

    @Override
    public void setInitialFocus() {
    }

}
