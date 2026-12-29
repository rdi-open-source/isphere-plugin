/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspacefileeditor;

import java.io.File;
import java.util.Date;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IEditorInput;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PartInitException;

import biz.isphere.base.internal.DialogSettingsManager;
import biz.isphere.base.internal.FileHelper;
import biz.isphere.base.internal.UIHelper;
import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.dataspace.IDataSpace;
import biz.isphere.core.dataspace.file.BusyFileWriter;
import biz.isphere.core.dataspace.file.DataSpaceExportHandler;
import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.dataspace.file.DataSpaceFileError;
import biz.isphere.core.dataspace.file.DataSpaceFileMessages;
import biz.isphere.core.dataspace.file.DataSpaceFileWriteException;
import biz.isphere.core.dataspace.file.DataSpaceTarget;
import biz.isphere.core.dataspace.file.ExportDataSpaceJob;
import biz.isphere.core.dataspace.file.QuestionDialog;
import biz.isphere.core.dataspaceeditor.AbstractDataSpaceEditor;
import biz.isphere.core.swt.widgets.extension.handler.WidgetFactoryContributionsHandler;
import biz.isphere.core.swt.widgets.extension.point.IFileDialog;

/**
 * Editor of a data space object (user space or data area), that was read from a
 * PC file. The content can be changed without a connection to the IBM i.
 * <ul>
 * <li>Save (Ctrl+S) writes the content back to the PC file. All keys of the
 * properties file are kept.</li>
 * <li>Save As writes the content to an object of the IBM i, the user enters.
 * The tab stays the tab of the PC file.</li>
 * </ul>
 */
public class DataSpaceFileEditor extends AbstractDataSpaceEditor {

    public static final String ID = "biz.isphere.core.dataspacefileeditor.DataSpaceFileEditor"; //$NON-NLS-1$

    private static final String LAST_OPEN_PATH = "LAST_OPEN_PATH"; //$NON-NLS-1$

    /**
     * Asks the user for a <code>.bin</code> file and opens it in a new tab.
     * When the file is already open, its tab is activated.
     *
     * @param shell - parent shell
     * @param prefilledTarget - object selected in the Remote Systems view, for
     *        "Save As", or <code>null</code>
     */
    public static void openFile(Shell shell, DataSpaceTarget prefilledTarget) {

        File binFile = selectFile(shell);
        if (binFile == null) {
            return;
        }

        IWorkbenchPage page = UIHelper.getActivePage();
        IEditorPart openEditor = page.findEditor(new DataSpaceFileEditorInput(binFile, null, null));
        if (openEditor != null) {
            page.activate(openEditor);
            return;
        }

        DataSpaceFile dataSpaceFile;
        try {
            dataSpaceFile = DataSpaceFile.read(binFile);
        } catch (Exception e) {
            ISpherePlugin.logError("Failed to read data space file: " + binFile, e); //$NON-NLS-1$
            MessageDialog.openError(shell, Messages.E_R_R_O_R,
                Messages.bind(Messages.DataSpaceFile_Failed_to_read_file_A_B, binFile.getPath(), DataSpaceFileMessages.getMessage(e)));
            return;
        }

        if (!dataSpaceFile.hasPropertiesFile()) {
            MessageDialog.openWarning(shell, Messages.DataSpaceFile_Open_PC_File,
                Messages.bind(Messages.DataSpaceFile_No_properties_file_A, binFile.getName()));
        }

        if (!dataSpaceFile.isTypeKnown() || !DataSpaceFile.isValidCcsid(dataSpaceFile.getCcsid())) {
            DataSpaceTypeDialog typeDialog = new DataSpaceTypeDialog(shell, dataSpaceFile, binFile);
            if (typeDialog.open() != Dialog.OK) {
                return;
            }
        }

        DataSpaceFileError error = dataSpaceFile.checkContent();
        if (error != null) {
            MessageDialog.openError(shell, Messages.E_R_R_O_R,
                Messages.bind(Messages.DataSpaceFile_Content_does_not_match_A_B, binFile.getName(), DataSpaceFileMessages.getMessage(error)));
            return;
        }

        DataSpaceFileEditorInput input = new DataSpaceFileEditorInput(binFile, new FileDataSpace(dataSpaceFile),
            getPrefill(prefilledTarget, dataSpaceFile));
        try {
            page.openEditor(input, ID);
        } catch (PartInitException e) {
            ISpherePlugin.logError("Failed to open data space file editor: " + binFile, e); //$NON-NLS-1$
            MessageDialog.openError(shell, Messages.E_R_R_O_R, e.getLocalizedMessage());
        }
    }

    private static File selectFile(Shell shell) {

        DialogSettingsManager settings = new DialogSettingsManager(ISpherePlugin.getDefault().getDialogSettings(), DataSpaceFileEditor.class);

        IFileDialog dialog = new WidgetFactoryContributionsHandler().getFileDialog(shell, SWT.OPEN);
        dialog.setText(Messages.DataSpaceFile_Open_PC_File);
        dialog.setFilterNames(new String[] { "Data space (*.bin)", FileHelper.getAllFilesText() }); //$NON-NLS-1$
        dialog.setFilterExtensions(new String[] { "*.bin", FileHelper.getAllFilesFilter() }); //$NON-NLS-1$
        dialog.setFilterPath(settings.loadValue(LAST_OPEN_PATH, System.getProperty("user.home"))); //$NON-NLS-1$

        String fileName = dialog.open();
        if (fileName == null) {
            return null;
        }

        settings.storeValue(LAST_OPEN_PATH, dialog.getFilterPath());

        return new File(fileName);
    }

    /**
     * Returns the target, that "Save As" proposes: the object selected in the
     * Remote Systems view, when it has the type of the content, otherwise only
     * its connection and library.
     */
    private static DataSpaceTarget getPrefill(DataSpaceTarget selection, DataSpaceFile dataSpaceFile) {

        if (selection == null) {
            return null;
        }

        String name = selection.getName();
        if (name != null && !dataSpaceFile.getObjectType().equals(selection.getObjectType())) {
            name = null;
        }

        return new DataSpaceTarget(selection.getConnectionName(), selection.getLibrary(), name, dataSpaceFile.getObjectType());
    }

    @Override
    protected IDataSpace initDataSpace(IEditorInput anInput) throws PartInitException {

        if (!(anInput instanceof DataSpaceFileEditorInput)) {
            throw new PartInitException("Invalid editor input: " + anInput); //$NON-NLS-1$
        }

        DataSpaceFileEditorInput input = (DataSpaceFileEditorInput)anInput;
        setTitleImage(ISpherePlugin.getDefault().getImageRegistry().get(input.getImageID()));
        setTitleToolTip(input.getToolTipText());

        return input.getDataSpace();
    }

    @Override
    protected boolean isContentEditable() {
        return true;
    }

    @Override
    protected String getNotEditableMessage() {
        return null;
    }

    @Override
    public boolean isSaveAsAllowed() {
        return true;
    }

    private DataSpaceFileEditorInput getFileEditorInput() {
        return (DataSpaceFileEditorInput)getEditorInput();
    }

    /**
     * Writes the content back to the PC file, it was read from.
     */
    @Override
    public void doSave(IProgressMonitor monitor) {

        DataSpaceFileEditorInput input = getFileEditorInput();
        File binFile = input.getBinFile();

        File readOnlyFile = DataSpaceFile.getReadOnlyFile(binFile);
        if (readOnlyFile != null) {
            MessageDialog.openError(getSite().getShell(), Messages.E_R_R_O_R,
                Messages.bind(Messages.DataSpaceFile_File_A_is_read_only, readOnlyFile.getPath()));
            monitor.setCanceled(true);
            return;
        }

        if (input.isChangedOnDisk() && !QuestionDialog.openDefaultNo(getSite().getShell(), Messages.Question,
            Messages.bind(Messages.DataSpaceFile_File_A_changed_on_disk, binFile.getPath()))) {
            monitor.setCanceled(true);
            return;
        }

        if (isDirty() && !applyFieldsToDataSpace(monitor)) {
            setDirty(true);
            return;
        }

        DataSpaceFile dataSpaceFile = input.getDataSpaceFile();
        try {
            BusyFileWriter.write(getSite().getShell(), binFile, dataSpaceFile.getBytes(),
                dataSpaceFile.createWriteBackProperties(ExportDataSpaceJob.getExportBy(), new Date()), null);
            input.updateFileState();
            setDirty(false);
        } catch (Exception e) {
            if (!(e instanceof DataSpaceFileWriteException)) {
                ISpherePlugin.logError("Failed to save data space file: " + binFile, e); //$NON-NLS-1$
            }
            setDirty(true);
            monitor.setCanceled(true);
            MessageDialog.openError(getSite().getShell(), Messages.E_R_R_O_R,
                Messages.bind(Messages.DataSpaceFile_Failed_to_save_file_A_B, binFile.getPath(), DataSpaceFileMessages.getMessage(e)));
        }
    }

    /**
     * Writes the content to an object of the IBM i. The PC file is not changed;
     * the tab keeps its dirty state.
     */
    @Override
    public void doSaveAs() {

        if (!applyFieldsIfDirty()) {
            return;
        }

        DataSpaceFileEditorInput input = getFileEditorInput();
        DataSpaceFile dataSpaceFile = input.getDataSpaceFile();
        String sourceName = input.getBinFile().getName();
        Shell shell = getSite().getShell();

        SaveDataSpaceToIBMiDialog dialog = new SaveDataSpaceToIBMiDialog(shell, dataSpaceFile, sourceName, input.getSaveAsTarget());
        if (dialog.open() != Dialog.OK) {
            return;
        }

        DataSpaceTarget target = dialog.getTarget();
        SaveDataSpaceToIBMiOperation operation = new SaveDataSpaceToIBMiOperation(shell, dataSpaceFile, sourceName, target);
        operation.setPcFileUnsaved(isDirty());
        if (operation.run()) {
            input.setSavedTarget(new DataSpaceTarget(target.getConnectionName(), target.getLibrary(), target.getName(), target.getObjectType()));
        }
    }

    /**
     * Exports the content of the tab, with unsaved changes, to another PC file.
     */
    @Override
    public void doExport() {

        if (!applyFieldsIfDirty()) {
            return;
        }

        DataSpaceFileEditorInput input = getFileEditorInput();
        DataSpaceExportHandler.exportContent(getSite().getShell(), input.getDataSpaceFile(), input.getBinFile(), input.getSavedTarget());
    }

    /**
     * Takes the values of the fields into the content, when the tab was
     * changed. The tab stays dirty, because the PC file is not saved.
     *
     * @return <code>true</code>, if the values could be taken
     */
    private boolean applyFieldsIfDirty() {

        if (!isDirty()) {
            return true;
        }

        boolean applied = applyFieldsToDataSpace(new NullProgressMonitor());
        setDirty(true);

        return applied;
    }
}
