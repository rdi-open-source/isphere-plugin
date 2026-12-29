/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspacefileeditor;

import java.io.File;

import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.Path;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.ui.IPathEditorInput;
import org.eclipse.ui.IPersistableElement;

import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.dataspace.file.DataSpaceTarget;

/**
 * Editor input of a data space object, that was read from a PC file. Two inputs
 * are equal, when they refer to the same <code>.bin</code> file.
 */
public class DataSpaceFileEditorInput implements IPathEditorInput {

    private File binFile;
    private String canonicalPath;
    private FileDataSpace dataSpace;
    private FileState fileState;
    private DataSpaceTarget prefilledTarget;
    private DataSpaceTarget savedTarget;

    public DataSpaceFileEditorInput(File binFile, FileDataSpace dataSpace, DataSpaceTarget prefilledTarget) {
        this.binFile = binFile.getAbsoluteFile();
        this.canonicalPath = DataSpaceFile.getCanonicalPath(binFile);
        this.dataSpace = dataSpace;
        this.fileState = new FileState(binFile);
        this.prefilledTarget = prefilledTarget;
        this.savedTarget = null;
    }

    public File getBinFile() {
        return binFile;
    }

    public FileDataSpace getDataSpace() {
        return dataSpace;
    }

    public DataSpaceFile getDataSpaceFile() {
        return dataSpace.getDataSpaceFile();
    }

    /**
     * Returns the target of "Save As": the target of the last "Save As" of the
     * tab, or the object selected in the Remote Systems view, when the file was
     * opened, or <code>null</code>.
     *
     * @return target of "Save As" or <code>null</code>
     */
    public DataSpaceTarget getSaveAsTarget() {
        if (savedTarget != null) {
            return savedTarget;
        }
        return prefilledTarget;
    }

    /**
     * Returns the target of the last successful "Save As" of the tab.
     *
     * @return target or <code>null</code>
     */
    public DataSpaceTarget getSavedTarget() {
        return savedTarget;
    }

    public void setSavedTarget(DataSpaceTarget target) {
        this.savedTarget = target;
    }

    /**
     * Returns whether the <code>.bin</code> or the <code>.properties</code>
     * file changed on disk since they were read or saved.
     *
     * @return <code>true</code>, if a file changed
     */
    public boolean isChangedOnDisk() {
        return !fileState.equals(new FileState(binFile));
    }

    /**
     * Remembers the state of the files after they were saved.
     */
    public void updateFileState() {
        fileState = new FileState(binFile);
    }

    public IPath getPath() {
        return new Path(binFile.getPath());
    }

    public boolean exists() {
        return false;
    }

    public ImageDescriptor getImageDescriptor() {
        return ISpherePlugin.getImageDescriptor(getImageID());
    }

    public String getImageID() {
        if (DataSpaceFile.TYPE_USER_SPACE.equals(dataSpace.getObjectType())) {
            return ISpherePlugin.IMAGE_USER_SPACE;
        }
        return ISpherePlugin.IMAGE_DATA_AREA;
    }

    public String getName() {
        return binFile.getName();
    }

    public IPersistableElement getPersistable() {
        return null;
    }

    public String getToolTipText() {
        return binFile.getPath();
    }

    @SuppressWarnings("rawtypes")
    public Object getAdapter(Class adapter) {
        return null;
    }

    @Override
    public int hashCode() {
        return canonicalPath.hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        return canonicalPath.equals(((DataSpaceFileEditorInput)obj).canonicalPath);
    }

    /**
     * Length and time of the last modification of the <code>.bin</code> and the
     * <code>.properties</code> file.
     */
    private static class FileState {

        private long binLength;
        private long binLastModified;
        private boolean propertiesExists;
        private long propertiesLength;
        private long propertiesLastModified;

        public FileState(File binFile) {
            binLength = binFile.length();
            binLastModified = binFile.lastModified();
            File propertiesFile = DataSpaceFile.getPropertiesFile(binFile);
            propertiesExists = propertiesFile.exists();
            propertiesLength = propertiesFile.length();
            propertiesLastModified = propertiesFile.lastModified();
        }

        @Override
        public int hashCode() {
            return (int)(binLength ^ binLastModified ^ propertiesLength ^ propertiesLastModified);
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof FileState)) {
                return false;
            }
            FileState other = (FileState)obj;
            return binLength == other.binLength && binLastModified == other.binLastModified && propertiesExists == other.propertiesExists
                && propertiesLength == other.propertiesLength && propertiesLastModified == other.propertiesLastModified;
        }
    }
}
