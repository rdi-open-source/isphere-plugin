/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.dataspace;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.math.BigDecimal;

import org.junit.Test;

import biz.isphere.base.internal.ByteHelper;
import biz.isphere.core.dataspace.DesignerBytes;

/**
 * Tests the bytes of decimal and logical data areas, that the Data Space Editor
 * Designer edits, and of its decimal fields: zoned like an RPG subfield of type
 * ZONED. Offline, no IBM i needed.
 */
public class TestDesignerBytes {

    /**
     * Bytes of a zoned field with length 5 and 2 decimal positions, the value,
     * that RPG reads from them (<code>null</code> for decimal data error
     * 00907), and the test. Measured on IBM i 7.5 with a ZONED(5:2) subfield
     * over a CHAR(5) subfield, CRTBNDRPG with default values, T01 to T37 and
     * M01 to M13.
     */
    private static final String[][] RPG_READS = new String[][] { { "F0F0F1F5F0", "1.50", "T01 sign F" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F0F1F5C0", "1.50", "T02 sign C" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F0F1F5A0", "1.50", "T03 sign A" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F0F1F5E0", "1.50", "T04 sign E" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F0F1F5D0", "-1.50", "T05 sign D" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F0F1F5B0", "-1.50", "T06 sign B" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F0F1F590", null, "T07 sign 9" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "F0F0F1F500", null, "T08 sign 0" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "C0F0F1F5F0", "1.50", "T09 zone C in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "D0F0F1F5F0", "1.50", "T10 zone D in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "A0F0F1F5F0", "1.50", "T11 zone A in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "40F0F1F5F0", "1.50", "T12 zone 4 in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "60F0F1F5F0", "1.50", "T13 minus sign in front -0150" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "4EF0F1F2F3", null, "T14 plus sign in front +0123" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "F0F0F1FAF0", null, "T15 digit A in front" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "F0F0F0F0D0", "0.00", "T16 minus zero" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F0F1F5FA", null, "T17 digit A in the last byte" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "0000000000", null, "T18 hexadecimal zeros" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "4040404040", null, "T19 blanks" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "E0F0F1F5F0", "1.50", "T20 zone E in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "00F0F1F5F0", "1.50", "T21 zone 0 in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "10F0F1F5F0", "1.50", "T22 zone 1 in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "20F0F1F5F0", "1.50", "T23 zone 2 in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "30F0F1F5F0", "1.50", "T24 zone 3 in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "50F0F1F5F0", "1.50", "T25 zone 5 in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "70F0F1F5F0", "1.50", "T26 zone 7 in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "80F0F1F5F0", "1.50", "T27 zone 8 in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "90F0F1F5F0", "1.50", "T28 zone 9 in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "B0F0F1F5F0", "1.50", "T29 zone B in front" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F0F1F510", null, "T30 sign 1" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "F0F0F1F520", null, "T31 sign 2" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "F0F0F1F530", null, "T32 sign 3" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "F0F0F1F540", null, "T33 sign 4" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "F0F0F1F550", null, "T34 sign 5" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "F0F0F1F560", null, "T35 sign 6" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "F0F0F1F570", null, "T36 sign 7" }, //$NON-NLS-1$ //$NON-NLS-2$
        { "F0F0F1F580", null, "T37 sign 8" }, //$NON-NLS-1$ //$NON-NLS-2$
        // zones of the bytes 2 to 4, review round 1, question F1.1
        { "F060F1F5F0", "1.50", "M01 old form 0-150" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F060F0F0F1", "0.01", "M02 old form 0-001" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F0F060F5", "0.05", "M03 old form 000-5" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F060F5F0", "0.50", "M04 zone 6 in byte 3" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F0F160F0", "1.00", "M05 zone 6 in byte 4" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0C0F1F5F0", "1.50", "M06 zone C in byte 2" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0F0F1D5F0", "1.50", "M07 zone D in byte 4" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F01020F5F0", "0.50", "M08 zones 1 and 2 in bytes 2 and 3" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0A0B0F5F0", "0.50", "M09 zones A and B in bytes 2 and 3" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0606060F0", "0.00", "M10 zone 6 in bytes 2 to 4" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0404040F0", "0.00", "M11 zone 4 in bytes 2 to 4" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "F0000000F0", "0.00", "M12 zone 0 in bytes 2 to 4" }, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        { "C0C1D2B3D5", "-12.35", "M13 zones C, C, D, B, sign D" } //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    };

    @Test
    public void testDecimal() {
        assertDecimal("123.45", 5, 2, "F1F2F3F4F5"); //$NON-NLS-1$ //$NON-NLS-2$
        assertDecimal("1.50", 5, 2, "F0F0F1F5F0"); //$NON-NLS-1$ //$NON-NLS-2$
        assertDecimal("-1.25", 5, 2, "F0F0F1F2D5"); //$NON-NLS-1$ //$NON-NLS-2$
        assertDecimal("-1.50", 5, 2, "F0F0F1F5D0"); //$NON-NLS-1$ //$NON-NLS-2$
        // a negative value, that needs all digits, has bytes, too
        assertDecimal("-123.40", 5, 2, "F1F2F3F4D0"); //$NON-NLS-1$ //$NON-NLS-2$
        assertDecimal("-12345", 5, 0, "F1F2F3F4D5"); //$NON-NLS-1$ //$NON-NLS-2$
        assertDecimal("-0.12345", 5, 5, "F1F2F3F4D5"); //$NON-NLS-1$ //$NON-NLS-2$
        assertDecimal("-0.5", 1, 1, "D5"); //$NON-NLS-1$ //$NON-NLS-2$
        assertDecimal("0.000000000", 24, 9, "F0F0F0F0F0F0F0F0F0F0F0F0F0F0F0F0F0F0F0F0F0F0F0F0"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testDecimalZeroIsPositive() {
        // RPG writes -0 with the sign F
        assertEquals("F0F0F0F0F0", hex(DesignerBytes.fromDecimal(new BigDecimal("-0.00"), 5, 2))); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testDecimalDoesNotFit() {
        assertDoesNotFit("1234.5", 5, 2); //$NON-NLS-1$
        assertDoesNotFit("1.234", 5, 2); //$NON-NLS-1$
        assertDoesNotFit("-1234.5", 5, 2); //$NON-NLS-1$
    }

    @Test
    public void testFitsDecimal() {
        // negative values, that need all digits, or without integer digits
        assertFitsDecimal(true, "-123.40", 5, 2); //$NON-NLS-1$
        assertFitsDecimal(true, "-12345", 5, 0); //$NON-NLS-1$
        assertFitsDecimal(true, "-0.12345", 5, 5); //$NON-NLS-1$
        assertFitsDecimal(true, "-0.5", 1, 1); //$NON-NLS-1$
        assertFitsDecimal(true, "-99.99", 5, 2); //$NON-NLS-1$
        assertFitsDecimal(true, "-1.5", 5, 2); //$NON-NLS-1$
        assertFitsDecimal(true, "-1234", 5, 0); //$NON-NLS-1$
        assertFitsDecimal(true, "0.12345", 5, 5); //$NON-NLS-1$
        assertFitsDecimal(true, "0", 24, 9); //$NON-NLS-1$
        // values, that have more integer or decimal positions than the field
        assertFitsDecimal(false, "1234.5", 5, 2); //$NON-NLS-1$
        assertFitsDecimal(false, "-1234.5", 5, 2); //$NON-NLS-1$
        assertFitsDecimal(false, "1.234", 5, 2); //$NON-NLS-1$
        assertFitsDecimal(false, "-1.234", 5, 2); //$NON-NLS-1$
    }

    @Test
    public void testFitsDecimalNull() {
        // a value, that could not be read, is left to the editor of the
        // designer
        assertTrue(DesignerBytes.fitsDecimal(null, 5, 2));
    }

    @Test
    public void testToDecimalAsRpg() {
        for (String[] rpgRead : RPG_READS) {
            assertToDecimal(rpgRead[0], rpgRead[1], rpgRead[2], 0);
        }
    }

    @Test
    public void testToDecimalWithOffset() {
        // the field at offset 3 of a longer array, between other bytes
        for (String[] rpgRead : RPG_READS) {
            assertToDecimal(rpgRead[0], rpgRead[1], rpgRead[2], 3);
        }
    }

    @Test
    public void testDecimalInvalidBytes() {
        // ASCII digits of a PC file: the zone 3 of the last digit is no sign
        try {
            DesignerBytes.toDecimal("00150".getBytes(), 5, 2); //$NON-NLS-1$
            fail("NumberFormatException expected."); //$NON-NLS-1$
        } catch (NumberFormatException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("3030313530")); //$NON-NLS-1$
        }
    }

    @Test
    public void testIsCanonicalDecimal() {
        assertCanonical(true, "F0F0F1F5F0"); //$NON-NLS-1$
        assertCanonical(true, "F0F0F1F5D0"); //$NON-NLS-1$
        assertCanonical(true, "F1F2F3F4D0"); //$NON-NLS-1$
        assertCanonical(true, "F0F0F0F0F0"); //$NON-NLS-1$
        // RPG reads them, but the designer would write other bytes
        assertCanonical(false, "F0F0F1F5C0"); //$NON-NLS-1$
        assertCanonical(false, "F0F0F1F5B0"); //$NON-NLS-1$
        assertCanonical(false, "C0F0F1F5F0"); //$NON-NLS-1$
        assertCanonical(false, "60F0F1F5F0"); //$NON-NLS-1$
        assertCanonical(false, "F060F1F5F0"); //$NON-NLS-1$
        assertCanonical(false, "F0F0F0F0D0"); //$NON-NLS-1$
        // not a zoned decimal value
        assertCanonical(false, "F0F0F1F590"); //$NON-NLS-1$
        assertCanonical(false, "4EF0F1F2F3"); //$NON-NLS-1$
        assertCanonical(false, "4040404040"); //$NON-NLS-1$
        // beyond the end of the bytes
        assertFalse(DesignerBytes.isCanonicalDecimal(ByteHelper.parseHexString("F0F0F1F5F0"), 1, 5, 2)); //$NON-NLS-1$
    }

    @Test
    public void testBoolean() {
        assertArrayEquals("1".getBytes(), DesignerBytes.fromBoolean(true)); //$NON-NLS-1$
        assertArrayEquals("0".getBytes(), DesignerBytes.fromBoolean(false)); //$NON-NLS-1$
        assertTrue(DesignerBytes.toBoolean("1".getBytes())); //$NON-NLS-1$
        assertFalse(DesignerBytes.toBoolean("0".getBytes())); //$NON-NLS-1$
        // any other byte is false, e.g. x'F1' of the PC file
        assertFalse(DesignerBytes.toBoolean(new byte[] { (byte)0xF1 }));
    }

    private void assertDecimal(String value, int length, int decimalPositions, String hexBytes) {
        byte[] bytes = DesignerBytes.fromDecimal(new BigDecimal(value), length, decimalPositions);
        assertEquals(value, hexBytes, hex(bytes));
        assertEquals(value, DesignerBytes.toDecimal(bytes, length, decimalPositions).toPlainString());
        assertTrue(value, DesignerBytes.isCanonicalDecimal(bytes, 0, length, decimalPositions));
    }

    private void assertToDecimal(String hexBytes, String expected, String test, int offset) {

        byte[] field = ByteHelper.parseHexString(hexBytes);
        byte[] bytes = new byte[offset + field.length + 3];
        for (int i = 0; i < bytes.length; i++) {
            // digits with a sign, that must not be read
            bytes[i] = (byte)0xD9;
        }
        System.arraycopy(field, 0, bytes, offset, field.length);

        if (expected == null) {
            try {
                BigDecimal value = DesignerBytes.toDecimal(bytes, offset, field.length, 2);
                fail(test + ": NumberFormatException expected, but got " + value.toPlainString()); //$NON-NLS-1$
            } catch (NumberFormatException e) {
                assertTrue(test + ": " + e.getMessage(), e.getMessage().contains(hexBytes)); //$NON-NLS-1$
            }
        } else {
            assertEquals(test, expected, DesignerBytes.toDecimal(bytes, offset, field.length, 2).toPlainString());
        }
    }

    private void assertCanonical(boolean expected, String hexBytes) {

        byte[] field = ByteHelper.parseHexString(hexBytes);
        assertEquals(hexBytes, expected, DesignerBytes.isCanonicalDecimal(field, 0, field.length, 2));

        // at offset 2 of a longer array
        byte[] bytes = new byte[field.length + 4];
        System.arraycopy(field, 0, bytes, 2, field.length);
        assertEquals(hexBytes + " at offset 2", expected, DesignerBytes.isCanonicalDecimal(bytes, 2, field.length, 2)); //$NON-NLS-1$
    }

    private void assertFitsDecimal(boolean expected, String value, int length, int decimalPositions) {
        BigDecimal decimal = new BigDecimal(value);
        boolean fits = DesignerBytes.fitsDecimal(decimal, length, decimalPositions);
        assertEquals(value, expected, fits);

        // fitsDecimal() is false exactly when fromDecimal() throws
        boolean converted;
        try {
            DesignerBytes.fromDecimal(decimal, length, decimalPositions);
            converted = true;
        } catch (IllegalArgumentException e) {
            converted = false;
        }
        assertEquals(value, converted, fits);
    }

    private void assertDoesNotFit(String value, int length, int decimalPositions) {
        try {
            DesignerBytes.fromDecimal(new BigDecimal(value), length, decimalPositions);
            fail("IllegalArgumentException expected for " + value); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            // expected
        }
    }

    private String hex(byte[] bytes) {
        return ByteHelper.getHexString(bytes);
    }
}
