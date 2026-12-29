/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.file;

import java.io.File;
import java.io.IOException;

/**
 * Thrown, when a data space file cannot be written.
 */
public class DataSpaceFileWriteException extends IOException {

    private static final long serialVersionUID = -2861394612530125742L;

    /** An existing file is read-only. Nothing was written. */
    public static final int READ_ONLY = 1;

    /**
     * An existing file could not be replaced. The new content is left in the
     * temporary file.
     */
    public static final int NOT_REPLACED = 2;

    private int reason;
    private File file;
    private File tmpFile;

    public DataSpaceFileWriteException(int reason, File file, File tmpFile) {
        super(reason == READ_ONLY ? "File is read-only: " + file.getPath() : "File could not be replaced: " + file.getPath()); //$NON-NLS-1$ //$NON-NLS-2$
        this.reason = reason;
        this.file = file;
        this.tmpFile = tmpFile;
    }

    public int getReason() {
        return reason;
    }

    public File getFile() {
        return file;
    }

    /**
     * Returns the temporary file, that holds the new content, when the original
     * file could not be replaced.
     *
     * @return temporary file or <code>null</code>
     */
    public File getTmpFile() {
        return tmpFile;
    }
}
