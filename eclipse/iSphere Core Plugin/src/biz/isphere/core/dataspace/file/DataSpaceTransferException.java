/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.file;

/**
 * Thrown, when a data space object cannot be read from or written to the IBM i,
 * because it does not match the content or because it cannot be locked. The
 * user interface turns the reason into a message.
 */
public class DataSpaceTransferException extends Exception {

    private static final long serialVersionUID = 4385215593741902651L;

    /** The type of the data area is not supported: data area type. */
    public static final int UNSUPPORTED_DATA_AREA_TYPE = 1;

    /**
     * The object type of the target does not match: target type, content type.
     */
    public static final int OBJECT_TYPE_MISMATCH = 2;

    /** The data area type does not match: target type, content type. */
    public static final int DATA_AREA_TYPE_MISMATCH = 3;

    /** Length or decimal positions of a data area do not match. */
    public static final int LENGTH_MISMATCH = 4;

    /** The target changed since it was queried. */
    public static final int TARGET_CHANGED = 5;

    /** The target could not be locked: error message. */
    public static final int LOCK_FAILED = 6;

    /** The content is invalid for its type. */
    public static final int INVALID_CONTENT = 7;

    /**
     * The last byte of a user space of maximum length cannot be written by
     * jt400 and differs from the content: offset.
     */
    public static final int LAST_BYTE_NOT_WRITABLE = 8;

    private int reason;
    private String value1;
    private String value2;
    private DataSpaceFileError contentError;

    public DataSpaceTransferException(int reason, String value1, String value2) {
        super("Data space transfer failed, reason: " + reason + ", values: " + value1 + ", " + value2); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        this.reason = reason;
        this.value1 = value1;
        this.value2 = value2;
    }

    public DataSpaceTransferException(DataSpaceFileError contentError) {
        this(INVALID_CONTENT, null, null);
        this.contentError = contentError;
    }

    public int getReason() {
        return reason;
    }

    public String getValue1() {
        return value1;
    }

    public String getValue2() {
        return value2;
    }

    public DataSpaceFileError getContentError() {
        return contentError;
    }
}
