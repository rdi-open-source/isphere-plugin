/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspacefileeditor;

import java.io.File;

import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.IDialogSettings;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import biz.isphere.base.internal.DialogSettingsManager;
import biz.isphere.base.jface.dialogs.XDialog;
import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.internal.Size;
import biz.isphere.core.swt.widgets.WidgetFactory;

/**
 * Asks the user for the type of the content of a PC file, whose properties do
 * not say it, e.g. a file of the writer of iRPGUnit. A user space is selected
 * by default. A file, whose properties say the type, but no CCSID, that iSphere
 * can convert, is asked only for the CCSID of its text fields.
 */
public class DataSpaceTypeDialog extends XDialog {

    private static final String LAST_CCSID = "LAST_CCSID"; //$NON-NLS-1$
    private static final int DEFAULT_CCSID = 37;

    private DataSpaceFile dataSpaceFile;
    private File binFile;

    private Button radioUserSpace;
    private Button radioCharacter;
    private Button radioDecimal;
    private Button radioLogical;
    private Text textDigits;
    private Text textDecimalPositions;
    private Text textCcsid;

    public DataSpaceTypeDialog(Shell parentShell, DataSpaceFile dataSpaceFile, File binFile) {
        super(parentShell);
        this.dataSpaceFile = dataSpaceFile;
        this.binFile = binFile;
    }

    @Override
    protected Control createDialogArea(Composite parent) {

        Composite container = (Composite)super.createDialogArea(parent);
        container.setLayout(new GridLayout(2, false));

        Label info = new Label(container, SWT.WRAP);
        info.setText(getInfoText());
        GridData infoLayoutData = new GridData(SWT.FILL, SWT.TOP, true, false, 2, 1);
        infoLayoutData.widthHint = Size.getSize(380);
        info.setLayoutData(infoLayoutData);

        radioUserSpace = createRadioButton(container, Messages.DataSpaceFile_User_space);
        radioCharacter = createRadioButton(container, Messages.DataSpaceFile_Character_data_area);
        radioDecimal = createRadioButton(container, Messages.DataSpaceFile_Decimal_data_area);

        textDigits = createIntegerField(container, Messages.DataSpaceFile_Digits_colon);
        textDecimalPositions = createIntegerField(container, Messages.DataSpaceFile_Decimal_positions_colon);

        radioLogical = createRadioButton(container, Messages.DataSpaceFile_Logical_data_area);

        Label labelCcsid = new Label(container, SWT.NONE);
        labelCcsid.setText(Messages.DataSpaceFile_CCSID_of_the_text_fields_colon);
        textCcsid = WidgetFactory.createIntegerText(container);
        textCcsid.setLayoutData(new GridData(Size.getSize(60), SWT.DEFAULT));

        setInitialValues();

        return container;
    }

    /**
     * Returns the text, that tells, why the dialog asks: the type is unknown,
     * or only the CCSID is missing or not supported.
     */
    private String getInfoText() {

        if (!dataSpaceFile.isTypeKnown()) {
            return Messages.bind(Messages.DataSpaceFile_Type_unknown_A, binFile.getName());
        } else if (!dataSpaceFile.hasCcsid()) {
            return Messages.bind(Messages.DataSpaceFile_CCSID_missing_A, binFile.getName());
        } else {
            return Messages.bind(Messages.DataSpaceFile_CCSID_not_supported_A_B, binFile.getName(), Integer.toString(dataSpaceFile.getCcsid()));
        }
    }

    private Button createRadioButton(Composite parent, String label) {
        Button button = WidgetFactory.createRadioButton(parent, label);
        button.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
        button.addSelectionListener(new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent event) {
                updateEnablement();
            }
        });
        return button;
    }

    private Text createIntegerField(Composite parent, String label) {
        Label labelField = new Label(parent, SWT.NONE);
        labelField.setText(label);
        GridData labelLayoutData = new GridData();
        labelLayoutData.horizontalIndent = Size.getSize(20);
        labelField.setLayoutData(labelLayoutData);
        Text text = WidgetFactory.createIntegerText(parent);
        text.setLayoutData(new GridData(Size.getSize(40), SWT.DEFAULT));
        return text;
    }

    private void setInitialValues() {

        String objectType = dataSpaceFile.getObjectType();
        String dataAreaType = dataSpaceFile.getDataAreaType();
        if (DataSpaceFile.TYPE_DATA_AREA.equals(objectType) && DataSpaceFile.DATA_AREA_CHARACTER.equals(dataAreaType)) {
            radioCharacter.setSelection(true);
        } else if (DataSpaceFile.TYPE_DATA_AREA.equals(objectType) && DataSpaceFile.DATA_AREA_DECIMAL.equals(dataAreaType)) {
            radioDecimal.setSelection(true);
        } else if (DataSpaceFile.TYPE_DATA_AREA.equals(objectType) && DataSpaceFile.DATA_AREA_LOGICAL.equals(dataAreaType)) {
            radioLogical.setSelection(true);
        } else {
            radioUserSpace.setSelection(true);
        }

        int byteLength = Math.max(1, dataSpaceFile.getBytes().length);
        int digits = dataSpaceFile.getLength() > 0 ? dataSpaceFile.getLength() : DataSpaceFile.getMaxPackedDigits(byteLength);
        int decimalPositions = dataSpaceFile.getDecimalPositions() >= 0 ? dataSpaceFile.getDecimalPositions() : 0;
        textDigits.setText(Integer.toString(digits));
        textDecimalPositions.setText(Integer.toString(decimalPositions));

        int ccsid = dataSpaceFile.getCcsid();
        if (!DataSpaceFile.isValidCcsid(ccsid)) {
            ccsid = getSettingsManager().loadIntValue(LAST_CCSID, DEFAULT_CCSID);
        }
        textCcsid.setText(Integer.toString(ccsid));

        updateEnablement();
    }

    private void updateEnablement() {
        boolean isDecimal = radioDecimal.getSelection();
        textDigits.setEnabled(isDecimal);
        textDecimalPositions.setEnabled(isDecimal);
    }

    @Override
    protected void okPressed() {

        int ccsid = parseInt(textCcsid.getText());
        if (!DataSpaceFile.isValidCcsid(ccsid)) {
            MessageDialog.openError(getShell(), Messages.E_R_R_O_R, Messages.bind(Messages.DataSpaceFile_Invalid_CCSID_A, textCcsid.getText()));
            textCcsid.setFocus();
            return;
        }

        if (radioDecimal.getSelection()) {
            int digits = parseInt(textDigits.getText());
            int decimalPositions = parseInt(textDecimalPositions.getText());
            if (digits < 1 || digits > DataSpaceFile.MAX_DECIMAL_DIGITS || decimalPositions < 0
                || decimalPositions > DataSpaceFile.MAX_DECIMAL_POSITIONS || decimalPositions > digits) {
                MessageDialog.openError(getShell(), Messages.E_R_R_O_R, Messages.DataSpaceFile_Invalid_decimal_length);
                textDigits.setFocus();
                return;
            }
            dataSpaceFile.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
            dataSpaceFile.setDataAreaType(DataSpaceFile.DATA_AREA_DECIMAL);
            dataSpaceFile.setLength(digits);
            dataSpaceFile.setDecimalPositions(decimalPositions);
        } else if (radioCharacter.getSelection()) {
            dataSpaceFile.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
            dataSpaceFile.setDataAreaType(DataSpaceFile.DATA_AREA_CHARACTER);
        } else if (radioLogical.getSelection()) {
            dataSpaceFile.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
            dataSpaceFile.setDataAreaType(DataSpaceFile.DATA_AREA_LOGICAL);
        } else {
            dataSpaceFile.setObjectType(DataSpaceFile.TYPE_USER_SPACE);
            dataSpaceFile.setDataAreaType(null);
        }

        dataSpaceFile.setCcsid(ccsid);
        getSettingsManager().storeValue(LAST_CCSID, ccsid);

        super.okPressed();
    }

    private int parseInt(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private DialogSettingsManager getSettingsManager() {
        return new DialogSettingsManager(ISpherePlugin.getDefault().getDialogSettings(), getClass());
    }

    @Override
    protected void createButtonsForButtonBar(Composite parent) {
        createButton(parent, IDialogConstants.OK_ID, Messages.OK, true);
        createButton(parent, IDialogConstants.CANCEL_ID, Messages.Cancel, false);
    }

    @Override
    protected void configureShell(Shell newShell) {
        super.configureShell(newShell);
        newShell.setText(Messages.DataSpaceFile_Type_of_the_content);
    }

    @Override
    protected boolean isResizable() {
        return true;
    }

    @Override
    protected Point getDefaultSize() {
        return getShell().computeSize(Size.getSize(420), SWT.DEFAULT, true);
    }

    @Override
    protected IDialogSettings getDialogBoundsSettings() {
        return super.getDialogBoundsSettings(ISpherePlugin.getDefault().getDialogSettings());
    }
}
