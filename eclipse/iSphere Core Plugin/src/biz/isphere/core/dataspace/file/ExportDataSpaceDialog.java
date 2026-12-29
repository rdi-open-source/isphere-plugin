/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.file;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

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
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import biz.isphere.base.internal.DialogSettingsManager;
import biz.isphere.base.internal.FileHelper;
import biz.isphere.base.jface.dialogs.XDialog;
import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.internal.Size;
import biz.isphere.core.swt.widgets.WidgetFactory;
import biz.isphere.core.swt.widgets.extension.handler.WidgetFactoryContributionsHandler;
import biz.isphere.core.swt.widgets.extension.point.IDirectoryDialog;
import biz.isphere.core.swt.widgets.extension.point.IFileDialog;

/**
 * Asks for the <code>.bin</code> file (one object) or the folder (several
 * objects) of an export and for the CCSID of the text fields.
 */
public class ExportDataSpaceDialog extends XDialog {

    private static final String LAST_FOLDER = "LAST_FOLDER"; //$NON-NLS-1$
    private static final String CCSID_HISTORY = "CCSID_HISTORY"; //$NON-NLS-1$
    private static final int MAX_CCSID_HISTORY = 5;

    private boolean isFolder;
    private String proposedName;
    private String proposedFolder;
    private int proposedCcsid;
    private String ccsidHint;

    private Text textPath;
    private Combo comboCcsid;

    private File selectedFile;
    private int selectedCcsid;

    /**
     * Produces the dialog.
     *
     * @param parentShell - parent shell
     * @param isFolder - <code>true</code> for several objects
     * @param proposedFolder - proposed folder or <code>null</code> for the last
     *        folder
     * @param proposedName - proposed file name without extension, unused for a
     *        folder
     * @param proposedCcsid - proposed CCSID
     * @param ccsidHint - hint text under the CCSID
     */
    public ExportDataSpaceDialog(Shell parentShell, boolean isFolder, String proposedFolder, String proposedName, int proposedCcsid,
        String ccsidHint) {
        super(parentShell);
        this.isFolder = isFolder;
        this.proposedFolder = proposedFolder;
        this.proposedName = proposedName;
        this.proposedCcsid = proposedCcsid;
        this.ccsidHint = ccsidHint;
    }

    /**
     * Returns the selected <code>.bin</code> file or folder.
     */
    public File getSelectedFile() {
        return selectedFile;
    }

    public int getSelectedCcsid() {
        return selectedCcsid;
    }

    @Override
    protected Control createDialogArea(Composite parent) {

        Composite container = (Composite)super.createDialogArea(parent);
        container.setLayout(new GridLayout(3, false));

        Label labelPath = new Label(container, SWT.NONE);
        labelPath.setText(isFolder ? Messages.DataSpaceFile_Folder_colon : Messages.DataSpaceFile_File_colon);
        textPath = WidgetFactory.createText(container);
        textPath.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        Button buttonBrowse = WidgetFactory.createPushButton(container, Messages.DataSpaceFile_Browse);
        buttonBrowse.addSelectionListener(new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent event) {
                browse();
            }
        });

        Label labelCcsid = new Label(container, SWT.NONE);
        labelCcsid.setText(Messages.DataSpaceFile_CCSID_of_the_text_fields_colon);
        comboCcsid = WidgetFactory.createIntegerCombo(container);
        comboCcsid.setLayoutData(new GridData(Size.getSize(80), SWT.DEFAULT));
        new Label(container, SWT.NONE);

        new Label(container, SWT.NONE);
        Label labelHint = new Label(container, SWT.WRAP);
        labelHint.setText(ccsidHint);
        GridData hintLayoutData = new GridData(SWT.FILL, SWT.TOP, true, false, 2, 1);
        hintLayoutData.widthHint = Size.getSize(380);
        labelHint.setLayoutData(hintLayoutData);

        setInitialValues();

        return container;
    }

    private void setInitialValues() {

        DialogSettingsManager settings = getSettingsManager();

        String folder = proposedFolder;
        if (folder == null) {
            folder = settings.loadValue(LAST_FOLDER, System.getProperty("user.home")); //$NON-NLS-1$
        }

        if (isFolder) {
            textPath.setText(folder);
        } else {
            textPath.setText(new File(folder, proposedName + DataSpaceFile.EXTENSION_BIN).getPath());
        }

        List<String> ccsids = new ArrayList<String>();
        ccsids.add(Integer.toString(proposedCcsid));
        for (int ccsid : settings.loadIntValues(CCSID_HISTORY)) {
            String item = Integer.toString(ccsid);
            if (!ccsids.contains(item)) {
                ccsids.add(item);
            }
        }
        comboCcsid.setItems(ccsids.toArray(new String[ccsids.size()]));
        comboCcsid.select(0);
    }

    private void browse() {

        WidgetFactoryContributionsHandler factory = new WidgetFactoryContributionsHandler();
        if (isFolder) {
            IDirectoryDialog dialog = factory.getDirectoryDialog(getShell());
            dialog.setFilterPath(textPath.getText());
            String path = dialog.open();
            if (path != null) {
                textPath.setText(path);
            }
        } else {
            IFileDialog dialog = factory.getFileDialog(getShell(), SWT.SAVE);
            File file = new File(textPath.getText());
            dialog.setFilterNames(new String[] { "Data space (*.bin)", FileHelper.getAllFilesText() }); //$NON-NLS-1$
            dialog.setFilterExtensions(new String[] { "*.bin", FileHelper.getAllFilesFilter() }); //$NON-NLS-1$
            if (file.getParentFile() != null) {
                dialog.setFilterPath(file.getParentFile().getPath());
            }
            dialog.setFileName(file.getName());
            dialog.setOverwrite(false);
            String path = dialog.open();
            if (path != null) {
                textPath.setText(path);
            }
        }
    }

    @Override
    protected void okPressed() {

        int ccsid;
        try {
            ccsid = Integer.parseInt(comboCcsid.getText().trim());
        } catch (NumberFormatException e) {
            ccsid = -1;
        }

        if (!DataSpaceFile.isValidCcsid(ccsid)) {
            MessageDialog.openError(getShell(), Messages.E_R_R_O_R, Messages.bind(Messages.DataSpaceFile_Invalid_CCSID_A, comboCcsid.getText()));
            comboCcsid.setFocus();
            return;
        }

        String path = textPath.getText().trim();
        if (path.length() == 0) {
            textPath.setFocus();
            return;
        }

        File file = new File(path);
        if (!isFolder && !file.getName().toLowerCase().endsWith(DataSpaceFile.EXTENSION_BIN)) {
            file = new File(file.getPath() + DataSpaceFile.EXTENSION_BIN);
        }

        selectedFile = file;
        selectedCcsid = ccsid;

        DialogSettingsManager settings = getSettingsManager();
        settings.storeValue(LAST_FOLDER, isFolder ? file.getPath() : file.getAbsoluteFile().getParent());
        storeCcsidHistory(settings, ccsid);

        super.okPressed();
    }

    private void storeCcsidHistory(DialogSettingsManager settings, int ccsid) {
        List<Integer> history = new ArrayList<Integer>();
        history.add(Integer.valueOf(ccsid));
        for (int item : settings.loadIntValues(CCSID_HISTORY)) {
            if (!history.contains(Integer.valueOf(item)) && history.size() < MAX_CCSID_HISTORY) {
                history.add(Integer.valueOf(item));
            }
        }
        int[] values = new int[history.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = history.get(i).intValue();
        }
        settings.storeValue(CCSID_HISTORY, values);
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
        newShell.setText(Messages.DataSpaceFile_Export_to_PC_File);
    }

    @Override
    protected boolean isResizable() {
        return true;
    }

    @Override
    protected Point getDefaultSize() {
        return getShell().computeSize(Size.getSize(500), SWT.DEFAULT, true);
    }

    @Override
    protected IDialogSettings getDialogBoundsSettings() {
        return super.getDialogBoundsSettings(ISpherePlugin.getDefault().getDialogSettings());
    }
}
