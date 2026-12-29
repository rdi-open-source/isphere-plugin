/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.file;

/**
 * Describes why the content of a data space file does not match its type. The
 * user interface turns it into a message.
 */
public class DataSpaceFileError {

    /** The file is empty. */
    public static final int EMPTY = 1;

    /** The type of the content is unknown. */
    public static final int TYPE_UNKNOWN = 2;

    /** The content is too long: actual length, maximum length. */
    public static final int TOO_LONG = 3;

    /** The content has the wrong length: actual length, expected length. */
    public static final int WRONG_LENGTH = 4;

    /** Invalid length of a decimal data area: digits, decimal positions. */
    public static final int INVALID_DECIMAL_LENGTH = 5;

    /** The content is not a valid packed decimal value. */
    public static final int INVALID_PACKED_VALUE = 6;

    /** The content is neither x'F0' nor x'F1'. */
    public static final int INVALID_LOGICAL_VALUE = 7;

    private int reason;
    private int value1;
    private int value2;

    public DataSpaceFileError(int reason) {
        this(reason, 0, 0);
    }

    public DataSpaceFileError(int reason, int value1, int value2) {
        this.reason = reason;
        this.value1 = value1;
        this.value2 = value2;
    }

    public int getReason() {
        return reason;
    }

    public int getValue1() {
        return value1;
    }

    public int getValue2() {
        return value2;
    }

    @Override
    public String toString() {
        return "DataSpaceFileError(" + reason + ", " + value1 + ", " + value2 + ")"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }
}
