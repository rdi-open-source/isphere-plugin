/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace;

import java.math.BigDecimal;

import biz.isphere.base.internal.BigDecimalHelper;
import biz.isphere.core.dataspace.rse.DE;

/**
 * Converts the value of a decimal (*DEC) or logical (*LGL) data area to and
 * from the bytes of {@link IDataSpace#getBytes()} and
 * {@link IDataSpace#setBytes(byte[])}, which the Data Space Editor Designer
 * edits:
 * <ul>
 * <li>*DEC: the digits as characters of the default charset of the JVM, without
 * decimal point, as many characters as the data area has digits. A negative
 * sign takes the place of the first digit, e.g. <code>-0125</code> for -1.25
 * with length 5 and 2 decimal positions.</li>
 * <li>*LGL: <code>1</code> for true and <code>0</code> for false.</li>
 * </ul>
 * Because the negative sign takes the place of the first digit, a negative *DEC
 * value has no bytes, if its integer part needs all integer digits or if the
 * data area has only decimal positions, e.g. -123.40 with length 5 and 2
 * decimal positions, -12345 with length 5 and no decimal positions or -0.5 with
 * length 1 and 1 decimal position. {@link #fitsDecimal(BigDecimal, int, int)}
 * tells, whether a value has bytes.
 * <p>
 * The editor of objects of the IBM i and the editor of PC files use the same
 * conversion, so that an editor of the designer shows and saves the same value
 * in both.
 */
public final class DesignerBytes {

    private DesignerBytes() {
    }

    /**
     * Returns the bytes of the value of a decimal data area.
     *
     * @param value - value of the data area
     * @param length - total number of digits
     * @param decimalPositions - number of decimal positions
     * @return the digits as characters without decimal point
     * @throws IllegalArgumentException, if the value does not fit into
     *         <code>length</code> digits, the negative sign included, e.g.
     *         -123.45 with length 5 and 2 decimal positions
     */
    public static byte[] fromDecimal(BigDecimal value, int length, int decimalPositions) {
        String decimalValue = BigDecimalHelper.getFixLength(value, length, decimalPositions);
        return decimalValue.replaceAll("\\.", "").getBytes(); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns whether {@link #fromDecimal(BigDecimal, int, int)} can convert
     * the value of a decimal data area. A negative value cannot be converted,
     * if its integer part needs all integer digits or if the data area has only
     * decimal positions, because the negative sign takes the place of the first
     * digit, e.g. -123.40 with length 5 and 2 decimal positions.
     *
     * @param value - value of the data area or <code>null</code>, if it could
     *        not be read
     * @param length - total number of digits
     * @param decimalPositions - number of decimal positions
     * @return <code>true</code>, if the value can be converted or is
     *         <code>null</code>, otherwise <code>false</code>
     */
    public static boolean fitsDecimal(BigDecimal value, int length, int decimalPositions) {

        if (value == null) {
            return true;
        }

        try {
            fromDecimal(value, length, decimalPositions);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Returns the value of a decimal data area from its bytes.
     *
     * @param bytes - the digits as characters without decimal point
     * @param length - total number of digits
     * @param decimalPositions - number of decimal positions
     * @return value of the data area
     * @throws NumberFormatException, if the bytes are not a decimal value
     */
    public static BigDecimal toDecimal(byte[] bytes, int length, int decimalPositions) {
        String decimalValue = BigDecimalHelper.getFixLength(bytes, length, decimalPositions);
        return new BigDecimal(decimalValue);
    }

    /**
     * Returns the bytes of the value of a logical data area.
     *
     * @param value - value of the data area
     * @return <code>1</code> for true, <code>0</code> for false
     */
    public static byte[] fromBoolean(boolean value) {
        if (value) {
            return DE.BOOLEAN_TRUE_1.getBytes();
        } else {
            return DE.BOOLEAN_FALSE_0.getBytes();
        }
    }

    /**
     * Returns the value of a logical data area from its bytes.
     *
     * @param bytes - bytes of the value
     * @return <code>true</code> for <code>1</code>, otherwise
     *         <code>false</code>
     */
    public static boolean toBoolean(byte[] bytes) {
        return DE.BOOLEAN_TRUE_1.equals(new String(bytes));
    }
}
