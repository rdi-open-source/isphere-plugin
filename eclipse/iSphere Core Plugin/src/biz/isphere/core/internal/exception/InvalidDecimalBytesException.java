/*******************************************************************************
 * Copyright (c) 2012-2027 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.internal.exception;

import biz.isphere.base.internal.ByteHelper;
import biz.isphere.core.Messages;

/**
 * Thrown, when the Data Space Editor Designer saves a decimal data area (*DEC),
 * whose bytes are not a zoned decimal value, e.g. because a layout has a text
 * field over the data area and the user changed it. Nothing is saved. The
 * message names the bytes, the length and the decimal positions of the data
 * area.
 */
public class InvalidDecimalBytesException extends IllegalArgumentException {

    private static final long serialVersionUID = -1859340247460539618L;

    /**
     * Creates the exception for the bytes of a decimal data area, that are not
     * a zoned decimal value.
     *
     * @param bytes - bytes of the data area, as the editor wrote them
     * @param length - total number of digits of the data area
     * @param decimalPositions - number of decimal positions of the data area
     * @param cause - exception of the conversion
     */
    public InvalidDecimalBytesException(byte[] bytes, int length, int decimalPositions, NumberFormatException cause) {
        super(Messages.bind(Messages.DataSpaceEditor_Layout_wrote_no_decimal_value_A_B_C,
            new Object[] { ByteHelper.getHexString(bytes), Integer.toString(length), Integer.toString(decimalPositions) }), cause);
    }
}
