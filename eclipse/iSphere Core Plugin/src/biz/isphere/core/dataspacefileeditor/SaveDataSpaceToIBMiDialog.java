/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspacefileeditor;

import java.util.regex.Pattern;

import org.eclipse.jface.dialogs.Dialog;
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
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import biz.isphere.base.internal.DialogSettingsManager;
import biz.isphere.base.jface.dialogs.XDialog;
import biz.isphere.base.swt.widgets.UpperCaseOnlyVerifier;
import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.dataspace.file.DataSpaceTarget;
import biz.isphere.core.internal.Size;
import biz.isphere.core.swt.widgets.HistoryCombo;
import biz.isphere.core.swt.widgets.WidgetFactory;
import biz.isphere.core.swt.widgets.connectioncombo.ConnectionCombo;
import biz.isphere.core.swt.widgets.objectselector.ISelectQSYSObjectDialog;
import biz.isphere.core.swt.widgets.objectselector.ISelectedObject;
import biz.isphere.core.swt.widgets.objectselector.SelectQSYSObjectDialog;

/**
 * Asks for the target of "Save As" of the data space file editor: connection,
 * library and object on the IBM i. The type is given by the content. The values
 * for a new object are used only, when the target does not exist.
 */
public class SaveDataSpaceToIBMiDialog extends XDialog {

    private static final String CONNECTION = "CONNECTION"; //$NON-NLS-1$
    private static final String LIBRARY = "LIBRARY"; //$NON-NLS-1$
    private static final String LIBRARY_HISTORY = "LIBRARY_HISTORY"; //$NON-NLS-1$

    /** Name of the IBM i, not in quotes. */
    private static final Pattern NAME = Pattern.compile("[A-Z$#@][A-Z0-9$#@_.]{0,9}"); //$NON-NLS-1$

    private static final Pattern HEX_BYTE = Pattern.compile("[0-9A-Fa-f]{2}"); //$NON-NLS-1$

    private DataSpaceFile content;
    private String sourceName;
    private DataSpaceTarget proposal;

    private ConnectionCombo comboConnection;
    private HistoryCombo comboLibrary;
    private Text textObject;
    private Text textText;
    private Text textExtendedAttribute;
    private Button checkboxAutoExtend;
    private Text textInitialValue;

    private DataSpaceTarget target;

    /**
     * Produces the dialog.
     *
     * @param parentShell - parent shell
     * @param content - content to save
     * @param sourceName - name of the PC file
     * @param proposal - proposed target or <code>null</code>
     */
    public SaveDataSpaceToIBMiDialog(Shell parentShell, DataSpaceFile content, String sourceName, DataSpaceTarget proposal) {
        super(parentShell);
        this.content = content;
        this.sourceName = sourceName;
        this.proposal = proposal;
    }

    /**
     * Returns the target, the user entered.
     *
     * @return target
     */
    public DataSpaceTarget getTarget() {
        return target;
    }

    @Override
    protected Control createDialogArea(Composite parent) {

        Composite container = (Composite)super.createDialogArea(parent);
        container.setLayout(new GridLayout(3, false));

        createLabel(container, Messages.Connection_colon);
        comboConnection = WidgetFactory.createConnectionCombo(container, SWT.NONE);
        comboConnection.setLayoutData(createFillData(2));

        createLabel(container, Messages.Library_colon);
        comboLibrary = WidgetFactory.createNameHistoryCombo(container);
        comboLibrary.setLayoutData(createFillData(1));
        comboLibrary.addVerifyListener(new UpperCaseOnlyVerifier());
        Button buttonBrowse = WidgetFactory.createPushButton(container, Messages.DataSpaceFile_Browse);
        buttonBrowse.addSelectionListener(new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent event) {
                browseLibrary();
            }
        });

        createLabel(container, Messages.Object_colon);
        textObject = WidgetFactory.createUpperCaseText(container);
        textObject.setTextLimit(10);
        textObject.setLayoutData(createFillData(2));

        createLabel(container, Messages.Type_colon);
        Label labelType = new Label(container, SWT.NONE);
        labelType.setText(getTypeText());
        labelType.setLayoutData(createFillData(2));

        Group groupNewObject = new Group(container, SWT.NONE);
        groupNewObject.setText(Messages.DataSpaceFile_Values_for_a_new_object);
        groupNewObject.setLayout(new GridLayout(2, false));
        groupNewObject.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false, 3, 1));

        createLabel(groupNewObject, Messages.Text_colon);
        textText = WidgetFactory.createText(groupNewObject);
        textText.setTextLimit(50);
        textText.setLayoutData(createFillData(1));

        if (DataSpaceFile.TYPE_USER_SPACE.equals(content.getObjectType())) {
            createLabel(groupNewObject, Messages.DataSpaceFile_Extended_attribute_colon);
            textExtendedAttribute = WidgetFactory.createUpperCaseText(groupNewObject);
            textExtendedAttribute.setTextLimit(10);
            textExtendedAttribute.setLayoutData(createFillData(1));

            createLabel(groupNewObject, Messages.DataSpaceFile_Initial_value_colon);
            textInitialValue = WidgetFactory.createText(groupNewObject);
            textInitialValue.setTextLimit(2);
            textInitialValue.setLayoutData(new GridData(Size.getSize(30), SWT.DEFAULT));

            new Label(groupNewObject, SWT.NONE);
            checkboxAutoExtend = WidgetFactory.createCheckbox(groupNewObject, Messages.DataSpaceFile_Auto_extend);
        }

        setInitialValues();

        return container;
    }

    private String getTypeText() {
        if (DataSpaceFile.TYPE_USER_SPACE.equals(content.getObjectType())) {
            return content.getObjectType();
        }
        String type = content.getObjectType() + " " + content.getDataAreaType(); //$NON-NLS-1$
        if (DataSpaceFile.DATA_AREA_DECIMAL.equals(content.getDataAreaType())) {
            type = type + " (" + content.getLength() + ", " + content.getDecimalPositions() + ")"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        } else if (DataSpaceFile.DATA_AREA_CHARACTER.equals(content.getDataAreaType())) {
            type = type + " (" + content.getBytes().length + ")"; //$NON-NLS-1$ //$NON-NLS-2$
        }
        return type;
    }

    private void setInitialValues() {

        DialogSettingsManager settings = getSettingsManager();
        comboLibrary.load(settings, LIBRARY_HISTORY);

        String connectionName;
        String library;
        String objectName;
        if (proposal != null) {
            connectionName = proposal.getConnectionName();
            library = proposal.getLibrary();
            objectName = proposal.getName();
        } else {
            connectionName = settings.loadValue(CONNECTION, null);
            library = settings.loadValue(LIBRARY, ""); //$NON-NLS-1$
            objectName = null;
        }

        if (objectName == null) {
            objectName = content.getObjectName();
        }
        if (objectName == null) {
            String baseName = DataSpaceFile.getBaseName(new java.io.File(sourceName)).toUpperCase();
            if (NAME.matcher(baseName).matches()) {
                objectName = baseName;
            }
        }

        if (connectionName != null) {
            comboConnection.setQualifiedConnectionName(connectionName);
        }
        comboLibrary.setText(nullToEmpty(library));
        textObject.setText(nullToEmpty(objectName));
        textText.setText(nullToEmpty(content.getText()));

        if (textExtendedAttribute != null) {
            textExtendedAttribute.setText(nullToEmpty(content.getExtendedAttribute()));
            int initialValue = content.getInitialValue() == null ? 0 : content.getInitialValue().intValue();
            String hex = Integer.toHexString(initialValue & 0xFF).toUpperCase();
            textInitialValue.setText(hex.length() == 1 ? "0" + hex : hex); //$NON-NLS-1$
            checkboxAutoExtend.setSelection(content.getAutoExtend() != null && content.getAutoExtend().booleanValue());
        }
    }

    private void browseLibrary() {

        if (!comboConnection.hasConnection()) {
            return;
        }

        ISelectQSYSObjectDialog dialog = SelectQSYSObjectDialog.createSelectLibraryDialog(getShell(), comboConnection.getQualifiedConnectionName());
        dialog.setLibraryListEnabled(true);
        dialog.setExpandLibraryListsEnabled(true);
        if (dialog.open() == Dialog.OK) {
            ISelectedObject selectedObject = dialog.getSelectedItem();
            comboLibrary.setText(selectedObject.getName());
        }
    }

    @Override
    protected void okPressed() {

        String connectionName = comboConnection.getQualifiedConnectionName();
        if (connectionName == null || connectionName.length() == 0) {
            MessageDialog.openError(getShell(), Messages.E_R_R_O_R, Messages.DataSpaceFile_Select_a_connection);
            comboConnection.setFocus();
            return;
        }

        String library = comboLibrary.getText().trim().toUpperCase();
        if (!NAME.matcher(library).matches()) {
            MessageDialog.openError(getShell(), Messages.E_R_R_O_R, Messages.bind(Messages.DataSpaceFile_Invalid_name_A, library));
            comboLibrary.setFocus();
            return;
        }

        String objectName = textObject.getText().trim().toUpperCase();
        if (!NAME.matcher(objectName).matches()) {
            MessageDialog.openError(getShell(), Messages.E_R_R_O_R, Messages.bind(Messages.DataSpaceFile_Invalid_name_A, objectName));
            textObject.setFocus();
            return;
        }

        String extendedAttribute = null;
        Integer initialValue = null;
        Boolean autoExtend = null;
        if (textExtendedAttribute != null) {
            extendedAttribute = textExtendedAttribute.getText().trim().toUpperCase();
            if (extendedAttribute.length() > 0 && !NAME.matcher(extendedAttribute).matches()) {
                MessageDialog.openError(getShell(), Messages.E_R_R_O_R, Messages.bind(Messages.DataSpaceFile_Invalid_name_A, extendedAttribute));
                textExtendedAttribute.setFocus();
                return;
            }
            if (!HEX_BYTE.matcher(textInitialValue.getText().trim()).matches()) {
                MessageDialog.openError(getShell(), Messages.E_R_R_O_R, Messages.DataSpaceFile_Invalid_initial_value);
                textInitialValue.setFocus();
                return;
            }
            initialValue = Integer.valueOf(Integer.parseInt(textInitialValue.getText().trim(), 16));
            autoExtend = Boolean.valueOf(checkboxAutoExtend.getSelection());
        }

        target = new DataSpaceTarget(connectionName, library, objectName, content.getObjectType());
        target.setNewObjectValues(textText.getText(), extendedAttribute, initialValue, autoExtend);

        DialogSettingsManager settings = getSettingsManager();
        settings.storeValue(CONNECTION, connectionName);
        settings.storeValue(LIBRARY, library);
        comboLibrary.updateHistory(library);
        comboLibrary.store();

        super.okPressed();
    }

    private void createLabel(Composite parent, String text) {
        Label label = new Label(parent, SWT.NONE);
        label.setText(text);
    }

    private GridData createFillData(int span) {
        return new GridData(SWT.FILL, SWT.CENTER, true, false, span, 1);
    }

    private String nullToEmpty(String value) {
        if (value == null) {
            return ""; //$NON-NLS-1$
        }
        return value;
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
        newShell.setText(Messages.DataSpaceFile_Save_to_IBM_i);
    }

    @Override
    protected boolean isResizable() {
        return true;
    }

    @Override
    protected Point getDefaultSize() {
        return getShell().computeSize(Size.getSize(450), SWT.DEFAULT, true);
    }

    @Override
    protected IDialogSettings getDialogBoundsSettings() {
        return super.getDialogBoundsSettings(ISpherePlugin.getDefault().getDialogSettings());
    }
}
