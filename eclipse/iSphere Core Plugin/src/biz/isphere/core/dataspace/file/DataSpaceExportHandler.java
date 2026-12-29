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
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Shell;

import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.ibmi.contributions.extension.handler.IBMiHostContributionsHandler;
import biz.isphere.core.internal.RemoteObject;

/**
 * Entry point of the export of data space objects to PC files: from the Remote
 * Systems view, from the editor of an object and from the editor of a PC file.
 */
public final class DataSpaceExportHandler {

    private static final int DEFAULT_CCSID = 37;

    private DataSpaceExportHandler() {
    }

    /**
     * Exports user spaces and data areas of the IBM i. One object goes to a
     * file, several objects go to a folder.
     *
     * @param shell - parent shell
     * @param connectionName - qualified name of the connection
     * @param objects - objects to export
     */
    public static void exportObjects(Shell shell, String connectionName, List<RemoteObject> objects) {

        if (objects.isEmpty()) {
            return;
        }

        int systemCcsid = IBMiHostContributionsHandler.getSystemCcsid(connectionName);
        int proposedCcsid = DataSpaceFile.isValidCcsid(systemCcsid) ? systemCcsid : DEFAULT_CCSID;
        String hint = Messages.bind(Messages.DataSpaceFile_CCSID_hint_A, Integer.toString(systemCcsid));

        boolean isFolder = objects.size() > 1;
        String proposedName = DataSpaceFile.toFileName(objects.get(0).getName());
        ExportDataSpaceDialog dialog = new ExportDataSpaceDialog(shell, isFolder, null, proposedName, proposedCcsid, hint);
        if (dialog.open() != Dialog.OK) {
            return;
        }

        List<File> files = new ArrayList<File>();
        if (isFolder) {
            Set<String> names = new HashSet<String>();
            for (RemoteObject object : objects) {
                String name = DataSpaceFile.toFileName(object.getName());
                if (!names.add(name.toUpperCase())) {
                    name = DataSpaceFile.toFileName(object.getName() + "_" + object.getLibrary() + "_" + object.getObjectType().substring(1)); //$NON-NLS-1$ //$NON-NLS-2$
                    names.add(name.toUpperCase());
                }
                files.add(new File(dialog.getSelectedFile(), name + DataSpaceFile.EXTENSION_BIN));
            }
        } else {
            files.add(dialog.getSelectedFile());
        }

        if (!confirmReplaceExistingFiles(shell, files)) {
            return;
        }

        ExportDataSpaceJob job = new ExportDataSpaceJob(connectionName, objects, files, dialog.getSelectedCcsid());
        job.setUser(true);
        job.schedule();
    }

    /**
     * Exports the content of the editor of a PC file to another PC file.
     *
     * @param shell - parent shell
     * @param content - content of the editor, with its unsaved changes
     * @param openedFile - <code>.bin</code> file, that is open in the editor
     * @param savedTarget - object of the last "Save As" or <code>null</code>
     */
    public static void exportContent(Shell shell, DataSpaceFile content, File openedFile, DataSpaceTarget savedTarget) {

        String proposedName;
        if (savedTarget != null) {
            proposedName = DataSpaceFile.toFileName(savedTarget.getName());
        } else if (content.getObjectName() != null) {
            proposedName = DataSpaceFile.toFileName(content.getObjectName());
        } else {
            proposedName = DataSpaceFile.getBaseName(openedFile) + "_copy"; //$NON-NLS-1$
        }

        String folder = openedFile.getParent();
        if (DataSpaceFile.getCanonicalPath(new File(folder, proposedName + DataSpaceFile.EXTENSION_BIN))
            .equals(DataSpaceFile.getCanonicalPath(openedFile))) {
            proposedName = proposedName + "_copy"; //$NON-NLS-1$
        }

        ExportDataSpaceDialog dialog = new ExportDataSpaceDialog(shell, false, folder, proposedName, content.getCcsid(),
            Messages.DataSpaceFile_CCSID_hint_file);
        if (dialog.open() != Dialog.OK) {
            return;
        }

        File file = dialog.getSelectedFile();
        if (DataSpaceFile.getCanonicalPath(file).equals(DataSpaceFile.getCanonicalPath(openedFile))) {
            MessageDialog.openError(shell, Messages.E_R_R_O_R, Messages.DataSpaceFile_Cannot_export_to_open_file);
            return;
        }

        List<File> files = new ArrayList<File>();
        files.add(file);
        if (!confirmReplaceExistingFiles(shell, files)) {
            return;
        }

        DataSpaceFile exportFile = copyForExport(content, savedTarget, dialog.getSelectedCcsid());
        try {
            BusyFileWriter.write(shell, file, exportFile.getBytes(), exportFile.createExportProperties(ExportDataSpaceJob.getExportBy(), new Date()),
                "iSphere export of " + openedFile.getName() + " (" + content.getObjectType() + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            MessageDialog.openInformation(shell, Messages.DataSpaceFile_Export_to_PC_File, Messages.bind(Messages.DataSpaceFile_Exported_A, "1")); //$NON-NLS-1$
        } catch (Exception e) {
            if (!(e instanceof DataSpaceFileWriteException)) {
                ISpherePlugin.logError("Failed to export " + openedFile + " to " + file, e); //$NON-NLS-1$ //$NON-NLS-2$
            }
            MessageDialog.openError(shell, Messages.E_R_R_O_R,
                Messages.bind(Messages.DataSpaceFile_Failed_to_save_file_A_B, file.getPath(), DataSpaceFileMessages.getMessage(e)));
        }
    }

    /**
     * Produces a copy of the content with the object of the last "Save As", if
     * any, and the CCSID of the export.
     */
    private static DataSpaceFile copyForExport(DataSpaceFile content, DataSpaceTarget savedTarget, int ccsid) {

        DataSpaceFile copy = new DataSpaceFile();
        copy.setBytes(content.getBytes());
        copy.setCcsid(ccsid);
        copy.setObjectType(content.getObjectType());
        copy.setDataAreaType(content.getDataAreaType());
        copy.setLength(content.getLength());
        copy.setDecimalPositions(content.getDecimalPositions());
        copy.setText(content.getText());
        copy.setExtendedAttribute(content.getExtendedAttribute());
        copy.setAutoExtend(content.getAutoExtend());
        copy.setInitialValue(content.getInitialValue());

        if (savedTarget != null) {
            copy.setObjectName(savedTarget.getName());
            copy.setObjectLibrary(savedTarget.getLibrary());
        } else {
            copy.setObjectName(content.getObjectName());
            copy.setObjectLibrary(content.getObjectLibrary());
        }

        return copy;
    }

    private static boolean confirmReplaceExistingFiles(Shell shell, List<File> files) {

        StringBuilder existing = new StringBuilder();
        for (File file : files) {
            appendIfExists(existing, file);
            appendIfExists(existing, DataSpaceFile.getPropertiesFile(file));
        }

        if (existing.length() == 0) {
            return true;
        }

        return QuestionDialog.openDefaultNo(shell, Messages.DataSpaceFile_Export_to_PC_File,
            Messages.bind(Messages.DataSpaceFile_Files_exist_A, existing.toString()));
    }

    private static void appendIfExists(StringBuilder buffer, File file) {
        if (file.exists()) {
            if (buffer.length() > 0) {
                buffer.append("\n"); //$NON-NLS-1$
            }
            buffer.append(file.getPath());
        }
    }
}
