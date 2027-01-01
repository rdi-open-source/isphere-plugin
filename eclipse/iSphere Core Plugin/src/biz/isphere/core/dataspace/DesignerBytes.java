/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace;

import java.math.BigDecimal;
import java.math.BigInteger;

import biz.isphere.base.internal.BigDecimalHelper;
import biz.isphere.base.internal.ByteHelper;
import biz.isphere.core.dataspace.rse.DE;

/**
 * Converts the value of a decimal (*DEC) or logical (*LGL) data area to and
 * from the bytes of {@link IDataSpace#getBytes()} and
 * {@link IDataSpace#setBytes(byte[])}, which the Data Space Editor Designer
 * edits, and the value of a decimal field of the designer to and from its
 * bytes:
 * <ul>
 * <li>*DEC and decimal fields: zoned like an RPG subfield of type ZONED, one
 * byte per digit, without decimal point, as many bytes as the data area or the
 * field has digits. The zone of the last digit is the sign. The designer writes
 * the digits x'F0' to x'F9' and the sign F (plus, also zero) or D (minus), e.g.
 * x'F0F0F1F2D5' for -1.25 with length 5 and 2 decimal positions, whatever the
 * CCSID. It reads the bytes as RPG does: the sign A, C, E or F is plus, B or D
 * is minus, the zones of the other digits are not checked. Any other sign or a
 * digit other than 0 to 9 is not a zoned decimal value.</li>
 * <li>*LGL: <code>1</code> for true and <code>0</code> for false.</li>
 * </ul>
 * The editor of objects of the IBM i and the editor of PC files use the same
 * conversion, so that an editor of the designer shows and saves the same value
 * in both.
 */
public final class DesignerBytes {

    private static final int ZONE_PLUS = 0xF0;
    private static final int ZONE_MINUS = 0xD0;

    private DesignerBytes() {
    }

    /**
     * Returns the zoned bytes of a decimal value.
     *
     * @param value - value of the data area or the field
     * @param length - total number of digits
     * @param decimalPositions - number of decimal positions
     * @return the digits x'F0' to x'F9', the zone of the last digit F for plus
     *         and zero or D for minus
     * @throws IllegalArgumentException, if the value has more integer or
     *         decimal positions than the data area or the field, e.g. 1234.5 or
     *         1.234 with length 5 and 2 decimal positions
     */
    public static byte[] fromDecimal(BigDecimal value, int length, int decimalPositions) {

        String digits = BigDecimalHelper.getDigits(value, length, decimalPositions);

        byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++) {
            bytes[i] = (byte)(ZONE_PLUS | (digits.charAt(i) - '0'));
        }

        if (value.signum() < 0) {
            bytes[length - 1] = (byte)(ZONE_MINUS | (bytes[length - 1] & 0x0F));
        }

        return bytes;
    }

    /**
     * Returns whether {@link #fromDecimal(BigDecimal, int, int)} can convert
     * the value of a decimal data area or a decimal field. It cannot, if the
     * value has more integer or decimal positions than the data area or the
     * field.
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
     * Returns the value of a decimal data area from its zoned bytes.
     *
     * @param bytes - zoned bytes of the value
     * @param length - total number of digits
     * @param decimalPositions - number of decimal positions
     * @return value of the data area
     * @throws NumberFormatException, if the bytes are not a zoned decimal value
     * @see #toDecimal(byte[], int, int, int)
     */
    public static BigDecimal toDecimal(byte[] bytes, int length, int decimalPositions) {
        return toDecimal(bytes, 0, length, decimalPositions);
    }

    /**
     * Returns the value of zoned bytes as RPG reads a subfield of type ZONED:
     * the digits of all bytes must be 0 to 9, the zone of the last byte is the
     * sign: A, C, E or F is plus, B or D is minus. The zones of the other bytes
     * are not checked. Minus zero is zero.
     *
     * @param bytes - bytes, that contain the value
     * @param offset - offset of the value in the bytes
     * @param length - total number of digits
     * @param decimalPositions - number of decimal positions
     * @return value of the bytes
     * @throws NumberFormatException, if the bytes are not a zoned decimal
     *         value, e.g. x'F0F0F1F590' with the sign 9 or x'4EF0F1F2F3'
     *         (<code>+0123</code>), that older versions of iSphere read as
     *         1.23; the message names the bytes
     */
    public static BigDecimal toDecimal(byte[] bytes, int offset, int length, int decimalPositions) {

        StringBuilder digits = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            int digit = bytes[offset + i] & 0x0F;
            if (digit > 9) {
                throw produceNotZonedException(bytes, offset, length);
            }
            digits.append((char)('0' + digit));
        }

        boolean isNegative;
        int sign = (bytes[offset + length - 1] & 0xF0) >> 4;
        switch (sign) {
        case 0xA:
        case 0xC:
        case 0xE:
        case 0xF:
            isNegative = false;
            break;
        case 0xB:
        case 0xD:
            isNegative = true;
            break;
        default:
            throw produceNotZonedException(bytes, offset, length);
        }

        BigDecimal value = new BigDecimal(new BigInteger(digits.toString()), decimalPositions);
        if (isNegative) {
            value = value.negate();
        }

        return value;
    }

    /**
     * Returns whether the bytes are a zoned decimal value, that
     * {@link #fromDecimal(BigDecimal, int, int)} would write as they are: the
     * zones of all digits but the last are F and the sign is F for plus and
     * zero or D for minus. Bytes, that RPG reads, but that the designer would
     * write otherwise, are not, e.g. the sign C, another zone in front, minus
     * zero or the old form x'F060F1F5F0' (<code>0-150</code>), that older
     * versions of iSphere wrote and that RPG reads as 1.50.
     *
     * @param bytes - bytes, that contain the value
     * @param offset - offset of the value in the bytes
     * @param length - total number of digits
     * @param decimalPositions - number of decimal positions
     * @return <code>true</code>, if the designer would write the same bytes,
     *         otherwise, also if the bytes are not a zoned decimal value and if
     *         the value is beyond the end of the bytes, <code>false</code>
     */
    public static boolean isCanonicalDecimal(byte[] bytes, int offset, int length, int decimalPositions) {

        if (length < 1 || offset < 0 || offset + length > bytes.length) {
            return false;
        }

        byte[] canonicalBytes;
        try {
            canonicalBytes = fromDecimal(toDecimal(bytes, offset, length, decimalPositions), length, decimalPositions);
        } catch (IllegalArgumentException e) {
            return false;
        }

        for (int i = 0; i < length; i++) {
            if (canonicalBytes[i] != bytes[offset + i]) {
                return false;
            }
        }

        return true;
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

    private static NumberFormatException produceNotZonedException(byte[] bytes, int offset, int length) {
        String hexBytes = ByteHelper.getHexString(ByteHelper.copyOfRange(bytes, offset, length));
        return new NumberFormatException("Bytes " + hexBytes + " are not a zoned decimal value."); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
