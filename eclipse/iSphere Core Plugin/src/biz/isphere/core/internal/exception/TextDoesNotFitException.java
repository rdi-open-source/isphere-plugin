/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.internal.exception;

import java.io.CharConversionException;
import java.text.MessageFormat;

/**
 * Thrown, when a text does not fit into the bytes of a field: the converted
 * text needs more bytes than the field has, or the remaining bytes of the field
 * cannot be filled with whole blanks of the CCSID, e.g. an odd number of bytes
 * with the blank x'0020' of CCSID 1200 or a CCSID without a blank, such as 953.
 * <p>
 * The exception does not use {@link biz.isphere.core.Messages}: the editors
 * show their own message with the label of the field or the length of the data
 * area.
 */
public class TextDoesNotFitException extends CharConversionException {

    private static final long serialVersionUID = -3528720641587931463L;

    private static final String TEXT_TOO_LONG = "The text needs {0} bytes and does not fit into the {1} bytes of the field."; //$NON-NLS-1$

    private static final String TEXT_REST_NOT_FILLABLE = "The remaining {0} bytes of the field cannot be filled with blanks of CCSID {1}."; //$NON-NLS-1$

    private final int neededBytes;
    private final int length;
    private final int ccsid;

    /**
     * Creates the exception for a text, that does not fit into the bytes of a
     * field.
     *
     * @param neededBytes - number of bytes of the converted text
     * @param length - number of bytes of the field
     * @param ccsid - CCSID of the text
     */
    public TextDoesNotFitException(int neededBytes, int length, int ccsid) {
        this.neededBytes = neededBytes;
        this.length = length;
        this.ccsid = ccsid;
    }

    /**
     * Returns the number of bytes of the converted text.
     *
     * @return number of bytes of the text
     */
    public int getNeededBytes() {
        return neededBytes;
    }

    /**
     * Returns the number of bytes of the field.
     *
     * @return length of the field
     */
    public int getLength() {
        return length;
    }

    /**
     * Returns the number of bytes of the field, that the text leaves and that
     * cannot be filled with whole blanks of the CCSID.
     *
     * @return remaining bytes or a negative number, if the text is too long
     */
    public int getRemainingBytes() {
        return length - neededBytes;
    }

    /**
     * Returns the CCSID of the text.
     *
     * @return CCSID
     */
    public int getCcsid() {
        return ccsid;
    }

    /**
     * Returns whether the text needs more bytes than the field has. Otherwise
     * the remaining bytes of the field cannot be filled with blanks.
     *
     * @return <code>true</code>, if the text is too long
     */
    public boolean isTooLong() {
        return neededBytes > length;
    }

    /**
     * Returns the English message.
     */
    @Override
    public String getMessage() {

        if (isTooLong()) {
            return MessageFormat.format(TEXT_TOO_LONG, Integer.toString(neededBytes), Integer.toString(length));
        } else {
            return MessageFormat.format(TEXT_REST_NOT_FILLABLE, Integer.toString(getRemainingBytes()), Integer.toString(ccsid));
        }
    }
}
