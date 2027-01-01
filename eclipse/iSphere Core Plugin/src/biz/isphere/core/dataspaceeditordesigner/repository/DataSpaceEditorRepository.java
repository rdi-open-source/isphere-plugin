/*******************************************************************************
 * Copyright (c) 2012-2023 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspaceeditordesigner.repository;

import java.io.File;
import java.io.FileFilter;
import java.io.InputStream;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import biz.isphere.base.internal.FileHelper;
import biz.isphere.base.internal.StringHelper;
import biz.isphere.base.internal.UIHelper;
import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.dataspaceeditordesigner.model.DEditor;
import biz.isphere.core.dataspaceeditordesigner.model.DReferencedObject;
import biz.isphere.core.dataspaceeditordesigner.model.DataSpaceEditorManager;
import biz.isphere.core.dataspaceeditordesigner.model.xml.XMLRegistryHelper;
import biz.isphere.core.internal.ISeries;
import biz.isphere.core.internal.ObjectHelper;
import biz.isphere.core.internal.RemoteObject;
import biz.isphere.core.internal.exception.DeleteFileException;
import biz.isphere.core.internal.exception.SaveFileException;
import biz.isphere.core.preferences.DoNotAskMeAgain;
import biz.isphere.core.preferences.DoNotAskMeAgainDialog;
import biz.isphere.core.xml.AbstractBaseXmlHelper;

/**
 * Class that manages holds the available editors for 'data space objects'.
 * <p>
 * It is separated from the {@link DataSpaceEditorManager} and the model classes
 * to enforce using the {@link DataSpaceEditorManager}.
 */
public final class DataSpaceEditorRepository {

    private static final String REPOSITORY_LOCATION = "dataSpaceEditors";

    private static final String FILE_EXTENSION = "dtaspced";

    private static final String EXAMPLES_LOCATION = "sample_dataSpaceEditors/"; //$NON-NLS-1$

    /**
     * Files of the example editors in the folder {@link #EXAMPLES_LOCATION} of
     * the plug-in: TSTDTAARA1, HYBRID1, TSTUSRSPC1.
     */
    private static final String[] EXAMPLE_EDITORS = { "00e06f62-f4a8-49ef-ab60-7f59a8306924.dtaspced", //$NON-NLS-1$
        "0ce657dc-b345-4300-957c-c7c177be6d1b.dtaspced", //$NON-NLS-1$
        "65dad53b-ea5a-4a59-86bd-008623bccc6a.dtaspced" }; //$NON-NLS-1$

    /**
     * The instance of this Singleton class.
     */
    private static DataSpaceEditorRepository instance;

    private String repositoryLocation;
    private Map<String, DEditor> dEditors;
    private boolean isLoaded;
    private DataSpaceEditorManager manager;

    private Date lastAskedTime;

    /**
     * Private constructor to ensure the Singleton pattern.
     */
    private DataSpaceEditorRepository() {
        String path = ISpherePlugin.getDefault().getStateLocation().toFile().getAbsolutePath();
        path = path + File.separator + REPOSITORY_LOCATION + File.separator;
        repositoryLocation = path;

        dEditors = new HashMap<String, DEditor>();
        manager = new DataSpaceEditorManager();
    }

    public void resetLastAsked() {
        lastAskedTime = null;
    }

    /**
     * Thread-safe method that returns the instance of this Singleton class.
     */
    public synchronized static DataSpaceEditorRepository getInstance() {
        if (instance == null) {
            instance = new DataSpaceEditorRepository();
        }
        return instance;
    }

    /**
     * Updates a given dialog or adds the dialog to the repository if the dialog
     * does not yet exist.
     * 
     * @param dEditor - Existing or new dialog
     * @throws SaveFileException
     */
    public void updateOrAddDialog(DEditor dEditor) throws SaveFileException {
        saveToXml(dEditor);
        getOrLoadEditors().put(dEditor.getKey(), dEditor);
    }

    public void deleteEditor(DEditor dEditor) throws DeleteFileException {
        deleteEditorOnDisk(dEditor);
        getOrLoadEditors().remove(dEditor.getKey());
    }

    /**
     * Returns the editor that is assigned to the specified key. The value of
     * key must match {@link DEditor#getKey()}.
     * 
     * @param key - key of an existing editor
     * @return the editor that is assigned to the key
     */
    public DEditor getDataSpaceEditor(String key) {

        return getOrLoadEditors().get(key);
    }

    /**
     * Returns all editors that exist in the repository.
     * 
     * @return list of existing editors
     */
    public DEditor[] getDataSpaceEditors() {
        return getDataSpaceEditorsInternal(false);
    }

    /**
     * Returns a copy of all editors that exist in the repository.
     * 
     * @return list of existing editors
     */
    public DEditor[] getCopyOfDataSpaceEditors() {
        return getDataSpaceEditorsInternal(true);
    }

    public DEditor[] getDataSpaceEditorsForObject(RemoteObject remoteObject) {
        Set<DEditor> dSelectedEditors = new TreeSet<DEditor>();

        for (DEditor dEditor : getDataSpaceEditorsInternal(false)) {
            if (editorSupportsObject(dEditor, remoteObject)) {
                dSelectedEditors.add(dEditor);
            }
        }

        return dSelectedEditors.toArray(new DEditor[dSelectedEditors.size()]);
    }

    public DEditor getDataSpaceEditorsForObject(RemoteObject remoteObject, String editorName) {

        for (DEditor dEditor : getDataSpaceEditorsInternal(false)) {
            if (editorSupportsObject(dEditor, remoteObject) && dEditor.getName().equals(editorName)) {
                return dEditor;
            }
        }

        return null;
    }

    public boolean editorSupportsObject(DEditor dEditor, RemoteObject remoteObject) {
        DReferencedObject[] referencedObjects = dEditor.getReferencedObjects();
        for (DReferencedObject dReferencedObject : referencedObjects) {
            if (remoteObjectMatchesReferencedObject(remoteObject, dReferencedObject)) {
                return true;
            }
        }
        return false;
    }

    private boolean remoteObjectMatchesReferencedObject(RemoteObject remoteObject, DReferencedObject dReferencedObject) {
        if (!remoteObject.getObjectType().equals(dReferencedObject.getType())) {
            return false;
        }
        if (!remoteObject.getName().equals(dReferencedObject.getName())) {
            return false;
        }
        if (!isLibrarySpecialValue(dReferencedObject.getLibrary())) {
            if (!remoteObject.getLibrary().equals(dReferencedObject.getLibrary())) {
                return false;
            }
        }
        return true;
    }

    private boolean isLibrarySpecialValue(String library) {
        if (ISeries.SPCVAL_LIBL.equals(library)) {
            return true;
        }
        return false;
    }

    private void saveToXml(DEditor dEditor) throws SaveFileException {

        File file = null;

        try {
            file = new File(getFileName(dEditor));
            XMLRegistryHelper.saveRegistryToXML(file, dEditor);
        } catch (Exception e) {
            ISpherePlugin.logError("*** Could not save data space editor " + getNameOrDescription(dEditor) + " to XML ***", e); //$NON-NLS-1$
            throw new SaveFileException(file);
        }
    }

    private String getFileName(DEditor dEditor) {
        return getRepositoryLocation() + dEditor.getKey() + "." + FILE_EXTENSION;
    }

    private DEditor[] getDataSpaceEditorsInternal(boolean clone) {

        DEditor[] editorItems = new DEditor[getOrLoadEditors().size()];

        int i = 0;
        for (DEditor dEditor : getOrLoadEditors().values()) {
            if (clone) {
                editorItems[i] = ObjectHelper.cloneVO(dEditor);
            } else {
                editorItems[i] = dEditor;
            }
            i++;
        }

        manager.resolveObjectReferences(editorItems);

        return editorItems;
    }

    /**
     * Returns the editors of the repository. Loads them once; an editor file,
     * that cannot be read, is skipped and named in the error log. Offers the
     * example editors, if the repository has no editor file and the user was
     * not asked since {@link #resetLastAsked()}.
     */
    private Map<String, DEditor> getOrLoadEditors() {

        if (!isLoaded) {
            dEditors = loadEditors(getRepositoryLocation());
            isLoaded = true;
        }

        if (dEditors.size() == 0 && lastAskedTime == null && !hasEditorFiles(getRepositoryLocation())) {

            lastAskedTime = Calendar.getInstance().getTime();

            Boolean createExampleDataSpaceEditorsConfirmed = DoNotAskMeAgainDialog.openConfirm(UIHelper.getActiveShell(),
                DoNotAskMeAgain.CONFIRM_CREATE_EXAMPLE_DATA_SPACE_EDITORS, Messages.Create_example_data_space_editors);

            if (createExampleDataSpaceEditorsConfirmed) {
                loadExampleEditors();
            }
        }

        return dEditors;
    }

    /**
     * Loads the example editors from the plug-in, one by one, and saves them to
     * the repository.
     */
    private void loadExampleEditors() {

        for (String exampleEditor : EXAMPLE_EDITORS) {
            try {

                DEditor dEditor = loadExampleEditor(EXAMPLES_LOCATION + exampleEditor);
                saveToXml(dEditor);
                dEditors.put(dEditor.getKey(), dEditor);

            } catch (Exception e) {
                ISpherePlugin.logError("*** Failed loading data space example editor: " + exampleEditor + " ***", e); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }
    }

    private DEditor loadExampleEditor(String resourceName) throws Exception {

        InputStream inputStream = getClass().getClassLoader().getResourceAsStream(resourceName);
        if (inputStream == null) {
            throw new Exception("Resource not found: " + resourceName); //$NON-NLS-1$
        }

        try {
            return XMLRegistryHelper.loadRegistryFromXML(inputStream);
        } finally {
            AbstractBaseXmlHelper.closeQuietly(inputStream);
        }
    }

    private Map<String, DEditor> loadEditors(String repositoryPath) {

        Map<String, DEditor> dEditors = new HashMap<String, DEditor>();

        File[] dEditorFiles = listEditorFiles(repositoryPath);
        if (dEditorFiles == null) {
            return dEditors;
        }

        for (File dEditorFile : dEditorFiles) {
            DEditor dialog = loadFromXml(dEditorFile);
            if (dialog != null && !dEditors.containsKey(dialog.getKey())) {
                dEditors.put(dialog.getKey(), dialog);
            }
        }

        return dEditors;
    }

    private boolean hasEditorFiles(String repositoryPath) {

        File[] dEditorFiles = listEditorFiles(repositoryPath);
        if (dEditorFiles == null || dEditorFiles.length == 0) {
            return false;
        }

        return true;
    }

    private File[] listEditorFiles(String repositoryPath) {

        FileFilter filter = new DynamicDialogFileFilter();
        return new File(repositoryPath).listFiles(filter);
    }

    private String getRepositoryLocation() {
        FileHelper.ensureDirectory(repositoryLocation);
        return repositoryLocation;
    }

    /**
     * Loads an editor from its file.
     * 
     * @param file - file of the editor
     * @return the editor or <code>null</code>, if the file cannot be read
     */
    private DEditor loadFromXml(File file) {

        try {
            return XMLRegistryHelper.loadRegistryFromXML(file);
        } catch (Exception e) {
            ISpherePlugin.logError("*** Could not load XML of data space editor from file: " + getPath(file) + " ***", e); //$NON-NLS-1$ //$NON-NLS-2$
            return null;
        }
    }

    private void deleteEditorOnDisk(DEditor dEditor) throws DeleteFileException {
        File dEditorFile = new File(getFileName(dEditor));
        if (dEditorFile.exists()) {
            dEditorFile.delete();
            if (dEditorFile.exists()) {
                throw new DeleteFileException(dEditorFile);
            }
        }
    }

    private String getNameOrDescription(DEditor dEditor) {

        if (dEditor == null) {
            return "[null]"; //$NON-NLS-1$
        }

        if (!StringHelper.isNullOrEmpty(dEditor.getDescription())) {
            return dEditor.getDescription();
        } else {
            return dEditor.getName();
        }
    }

    private String getPath(File file) {

        if (file == null) {
            return "[null]"; //$NON-NLS-1$
        }

        return file.getAbsolutePath();
    }

    /**
     * Thread-safe method that disposes the instance of this Singleton class.
     * <p>
     * This method is intended to be call from
     * {@link org.eclipse.ui.plugin.AbstractUIPlugin#stop(org.osgi.framework.BundleContext)}
     * to free the reference to itself.
     */
    public static void dispose() {
        if (instance != null) {
            instance = null;
        }
    }

    /**
     * Filter that filters the content of a directory for dialog files.
     */
    private class DynamicDialogFileFilter implements FileFilter {
        public boolean accept(File pathname) {
            if (FILE_EXTENSION.equalsIgnoreCase(FileHelper.getFileExtension(pathname))) {
                return true;
            }
            return false;
        }
    }
}