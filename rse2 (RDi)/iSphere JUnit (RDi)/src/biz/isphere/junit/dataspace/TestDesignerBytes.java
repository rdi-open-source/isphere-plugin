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

import biz.isphere.core.dataspace.DesignerBytes;

/**
 * Tests the bytes of decimal and logical data areas, that the Data Space Editor
 * Designer edits. Offline, no IBM i needed.
 */
public class TestDesignerBytes {

    @Test
    public void testDecimal() {
        assertDecimal("123.45", 5, 2, "12345"); //$NON-NLS-1$ //$NON-NLS-2$
        assertDecimal("-1.25", 5, 2, "-0125"); //$NON-NLS-1$ //$NON-NLS-2$
        assertDecimal("0.000000000", 24, 9, "000000000000000000000000"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testDecimalDoesNotFit() {
        // the negative sign takes the place of the first digit
        assertDoesNotFit("-123.45", 5, 2); //$NON-NLS-1$
        assertDoesNotFit("1234.5", 5, 2); //$NON-NLS-1$
        assertDoesNotFit("1.234", 5, 2); //$NON-NLS-1$
    }

    @Test
    public void testFitsDecimal() {
        // a negative value, whose integer part needs all integer digits, or a
        // negative value without integer digits
        assertFitsDecimal(false, "-123.40", 5, 2); //$NON-NLS-1$
        assertFitsDecimal(false, "-12345", 5, 0); //$NON-NLS-1$
        assertFitsDecimal(false, "-0.12345", 5, 5); //$NON-NLS-1$
        assertFitsDecimal(false, "-0.5", 1, 1); //$NON-NLS-1$
        assertFitsDecimal(true, "-99.99", 5, 2); //$NON-NLS-1$
        assertFitsDecimal(true, "-1.5", 5, 2); //$NON-NLS-1$
        assertFitsDecimal(true, "-1234", 5, 0); //$NON-NLS-1$
        assertFitsDecimal(true, "0.12345", 5, 5); //$NON-NLS-1$
        assertFitsDecimal(true, "0", 24, 9); //$NON-NLS-1$
        // values without negative sign, that do not fit
        assertFitsDecimal(false, "1234.5", 5, 2); //$NON-NLS-1$
        assertFitsDecimal(false, "1.234", 5, 2); //$NON-NLS-1$
    }

    @Test
    public void testFitsDecimalNull() {
        // a value, that could not be read, is left to the editor of the
        // designer
        assertTrue(DesignerBytes.fitsDecimal(null, 5, 2));
    }

    @Test
    public void testDecimalInvalidBytes() {
        try {
            DesignerBytes.toDecimal("12a45".getBytes(), 5, 2); //$NON-NLS-1$
            fail("NumberFormatException expected."); //$NON-NLS-1$
        } catch (NumberFormatException e) {
            // expected
        }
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

    private void assertDecimal(String value, int length, int decimalPositions, String digits) {
        byte[] bytes = DesignerBytes.fromDecimal(new BigDecimal(value), length, decimalPositions);
        assertArrayEquals(digits.getBytes(), bytes);
        assertEquals(value, DesignerBytes.toDecimal(bytes, length, decimalPositions).toPlainString());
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
}
