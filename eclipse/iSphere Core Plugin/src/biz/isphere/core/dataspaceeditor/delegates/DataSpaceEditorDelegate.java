/*******************************************************************************
 * Copyright (c) 2012-2015 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspaceeditor.delegates;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import biz.isphere.base.internal.ExceptionHelper;
import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.dataspace.IDataSpace;
import biz.isphere.core.dataspaceeditor.AbstractDataSpaceEditor;
import biz.isphere.core.dataspaceeditor.StatusLine;
import biz.isphere.core.dataspaceeditordesigner.listener.DataModifiedEvent;
import biz.isphere.core.dataspaceeditordesigner.listener.IWidgetModifyListener;
import biz.isphere.core.dataspaceeditordesigner.model.AbstractDWidget;
import biz.isphere.core.dataspaceeditordesigner.model.DDataSpaceValue;
import biz.isphere.core.dataspaceeditordesigner.model.DEditor;
import biz.isphere.core.dataspaceeditordesigner.model.DataSpaceEditorManager;
import biz.isphere.core.internal.exception.InvalidDecimalBytesException;
import biz.isphere.core.internal.exception.InvalidFieldValueException;
import biz.isphere.core.internal.exception.UnknownCharacterException;
import biz.isphere.core.internal.exception.ValueTooLargeException;

/**
 * Editor delegate that edits a data space using a provided editor.
 * <p>
 * The delegate implements all the specific stuff that is needed to edit a data
 * area of type *LGL.
 */
public class DataSpaceEditorDelegate extends AbstractDataSpaceEditorDelegate implements IWidgetModifyListener {

    private Shell shell;
    private DEditor dEditor;

    private DataSpaceEditorManager manager;
    private List<Control> controls;
    private DDataSpaceValue dataSpaceValue;
    private Composite dialogEditor;
    private String readErrorMessage;
    private String invalidDataMessage;

    public DataSpaceEditorDelegate(AbstractDataSpaceEditor aDataAreaEditor, DEditor dEditor) {
        super(aDataAreaEditor);
        this.shell = aDataAreaEditor.getSite().getShell();
        this.dEditor = dEditor;
        this.manager = new DataSpaceEditorManager();
    }

    @Override
    public void createPartControl(Composite aParent) {

        Composite editorArea = createEditorArea(aParent, 3);
        GridLayout editorAreaLayout = (GridLayout)editorArea.getLayout();
        editorAreaLayout.marginLeft = 0;
        GridData editorAreaLayoutData = new GridData(SWT.FILL, SWT.FILL, true, true);
        editorArea.setLayoutData(editorAreaLayoutData);

        ScrolledComposite scrollableArea = new ScrolledComposite(editorArea, SWT.H_SCROLL | SWT.V_SCROLL | SWT.BORDER);
        scrollableArea.setLayout(new GridLayout(1, false));
        scrollableArea.setLayoutData(new GridData(GridData.FILL_BOTH));
        scrollableArea.setExpandHorizontal(true);
        scrollableArea.setExpandVertical(true);

        int columnsPerEditorColumn = 2;
        dialogEditor = manager.createDialogArea(scrollableArea, dEditor, columnsPerEditorColumn);
        GridLayout dialogEditorLayout = (GridLayout)dialogEditor.getLayout();
        dialogEditorLayout.marginLeft = 0;

        controls = new ArrayList<Control>();
        if (dEditor == null) {

            Label errorLabel = new Label(dialogEditor, SWT.NONE);
            errorLabel.setText(Messages.No_editor_selected_Cannot_display_any_data);
        } else {

            AbstractDWidget[] widgets = dEditor.getWidgets();
            for (AbstractDWidget widget : widgets) {
                Control control = manager.createWidgetControlAndAddToParent(dialogEditor, columnsPerEditorColumn, widget);
                controls.add(control);
            }

            // Set screen value
            try {
                IDataSpace dataSpace = getWrappedDataSpace();
                byte[] bytes = getWrappedDataSpace().getBytes();
                dataSpaceValue = DDataSpaceValue.getCharacterInstance(dataSpace.getRemoteObject(), dataSpace.getCharacterDataAreaConverter(), bytes);
                setControlValues();
            } catch (Throwable e) {
                ISpherePlugin.logError(e.getMessage(), e);
                String message = ExceptionHelper.getLocalizedMessage(e);
                if (dataSpaceValue == null) {
                    readErrorMessage = message;
                }
                MessageDialog.openError(shell, Messages.E_R_R_O_R, message);
            }

            if (dataSpaceValue == null) {
                // Without a value, there is nothing to change and to save.
                dialogEditor.setEnabled(false);
            } else {
                // Add 'dirty' listener
                for (Control control : controls) {
                    manager.addControlModifyListener(control, this);
                }
            }
        }

        dialogEditor.layout();
        scrollableArea.setContent(dialogEditor);
        scrollableArea.setMinSize(dialogEditor.computeSize(SWT.DEFAULT, SWT.DEFAULT));
    }

    /**
     * Shows the data of the data space in the fields and remembers the fields,
     * that cannot show their data.
     */
    private void setControlValues() {

        for (Control control : controls) {
            manager.setControlValue(control, dataSpaceValue);
            clearFieldWithInvalidData(control);
        }

        updateInvalidDataMessage();
    }

    /**
     * Empties a text field, whose data cannot be converted, as it is after
     * opening the editor, also when it showed a value before saving, e.g. a
     * decimal field over a text field, that the user changed.
     */
    private void clearFieldWithInvalidData(Control control) {

        if (!(control instanceof Text) || !manager.hasInvalidDataError(control)) {
            return;
        }

        Text text = (Text)control;
        if (text.getText().length() > 0) {
            text.setText(""); //$NON-NLS-1$
            manager.getPayloadFromControl(control).setLoadedValue(text.getText());
        }
    }

    /**
     * Sets the hint of the status line, that names the fields, that cannot show
     * their data, or <code>null</code>, if all fields can show their data.
     */
    private void updateInvalidDataMessage() {

        StringBuilder labels = new StringBuilder();
        for (Control control : controls) {
            if (manager.hasInvalidDataWarning(control) || manager.hasInvalidDataError(control)) {
                if (labels.length() > 0) {
                    labels.append(", "); //$NON-NLS-1$
                }
                labels.append(manager.getPayloadFromControl(control).getWidget().getLabel());
            }
        }

        if (labels.length() == 0) {
            invalidDataMessage = null;
        } else {
            invalidDataMessage = Messages.bind(Messages.DataSpaceEditor_Fields_A_cannot_show_their_data, labels.toString());
        }
    }

    @Override
    public void setStatusMessage(String message) {

    }

    /**
     * Updates the status line. It shows the error, if the value could not be
     * read, otherwise the fields, that cannot show their data, or nothing.
     * <p>
     * The message is always shown: without a hint it is null, which clears the
     * message field.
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

        if (readErrorMessage != null) {
            statusLine.setMessage(readErrorMessage);
        } else {
            statusLine.setMessage(invalidDataMessage);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setEnabled(boolean isEnabled) {
        dialogEditor.setEnabled(isEnabled);
    }

    /**
     * Saves the fields, that the user changed. A field, that the user did not
     * change, keeps its bytes, also if it cannot show them, e.g. a yes/no field
     * over <code>Y</code>, a decimal field over blanks or a text field over a
     * hexadecimal zero. Of overlapping fields the changed one wins.
     */
    @Override
    public void doSave(IProgressMonitor aMonitor) {

        if (dataSpaceValue == null) {
            // The value could not be read: the fields are disabled and the
            // status line shows the error.
            aMonitor.setCanceled(true);
            return;
        }

        byte[] bytes = dataSpaceValue.getBytes();
        byte[] loadedBytes = bytes.clone();

        Throwable exception = null;
        for (Control control : controls) {
            if (manager.isControlValueChanged(control)) {
                exception = manager.updateDataSpaceFromControl(control, dataSpaceValue);
                if (exception != null) {
                    break;
                }
            }
        }

        if (exception == null) {
            try {
                getWrappedDataSpace().setBytes(bytes);
            } catch (Throwable e) {
                exception = e;
            }
        }

        if (exception != null) {
            /*
             * Restore the bytes, so that the next save does not write the value
             * of a field, that the user changed back in between.
             */
            System.arraycopy(loadedBytes, 0, bytes, 0, bytes.length);
        } else {
            /*
             * Show the saved data in all fields, e.g. in a field, that overlaps
             * a changed field. Before handleSaveResult(), because setText()
             * sets the editor dirty.
             */
            setControlValues();
        }

        handleSaveResult(aMonitor, exception);

        if (exception != null && mustLogException(exception)) {
            ISpherePlugin.logError(exception.getMessage(), exception);
        }
    }

    private boolean mustLogException(Throwable exception) {

        if (exception instanceof ValueTooLargeException) {
            return false;
        }

        if (exception instanceof UnknownCharacterException) {
            return false;
        }

        if (exception instanceof InvalidFieldValueException) {
            // invalid input of the user, e.g. a decimal field over 1.2.3
            return false;
        }

        if (exception instanceof InvalidDecimalBytesException) {
            // a layout with a text field over a decimal data area
            return false;
        }

        return true;
    }

    @Override
    public void setInitialFocus() {
        // nothing to do here
    }

    public void dataModified(DataModifiedEvent event) {
        setEditorDirty();
    }

}
