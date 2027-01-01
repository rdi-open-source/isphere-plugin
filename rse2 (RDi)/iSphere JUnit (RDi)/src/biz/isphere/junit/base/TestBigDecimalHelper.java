/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.base;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.math.BigDecimal;

import org.junit.Test;

import biz.isphere.base.internal.BigDecimalHelper;

/**
 * Tests the digits of a decimal value, that the Data Space Editor Designer
 * stores zoned in a data area.
 */
public class TestBigDecimalHelper {

    @Test
    public void testZeroWithNineDecimalPositions() {
        // new BigDecimal("0E-9").toString() is "0E-9"
        assertEquals("000000000000000000000000", getDigits("0E-9", 24, 9)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testSmallValue() {
        // new BigDecimal("1.23E-7").toString() is "1.23E-7"
        assertEquals("000000000000000000000123", getDigits("1.23E-7", 24, 9)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testPositiveValues() {
        assertEquals("00125", getDigits("1.25", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("00120", getDigits("1.2", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("12345", getDigits("123.45", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("00000", getDigits("0", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("12345", getDigits("12345", 5, 0)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("12345", getDigits("0.12345", 5, 5)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("5", getDigits("0.5", 1, 1)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("00100", getDigits("1E+2", 5, 0)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("00150", getDigits("1.500", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testNegativeValuesWithoutSign() {
        // the digits have no sign, the zone of the last digit is the sign
        assertEquals("00125", getDigits("-1.25", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("00001", getDigits("-0.01", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("12345", getDigits("-123.45", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("12345", getDigits("-12345", 5, 0)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("01234", getDigits("-0.01234", 5, 5)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("5", getDigits("-0.5", 1, 1)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("999999999999999999999999", getDigits("-999999999999999.999999999", 24, 9)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testValueTooLarge() {
        assertDoesNotFit("1234.5", 5, 2); //$NON-NLS-1$
        assertDoesNotFit("-1234.5", 5, 2); //$NON-NLS-1$
        assertDoesNotFit("1.5", 1, 1); //$NON-NLS-1$
        assertDoesNotFit("-100000", 5, 0); //$NON-NLS-1$
    }

    @Test
    public void testTooManyDecimalPositions() {
        // the value is not rounded
        assertDoesNotFit("1.239", 5, 2); //$NON-NLS-1$
        assertDoesNotFit("-1.239", 5, 2); //$NON-NLS-1$
        assertDoesNotFit("1.5", 5, 0); //$NON-NLS-1$
    }

    @Test
    public void testExceptionMessage() {
        try {
            getDigits("-1234.5", 5, 2); //$NON-NLS-1$
            fail("Expected an IllegalArgumentException, because -1234.5 does not fit into 5 digits with 2 decimal positions."); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            String message = e.getMessage();
            assertTrue("Message must contain the value: " + message, message.contains("-1234.5")); //$NON-NLS-1$ //$NON-NLS-2$
            assertTrue("Message must contain the length: " + message, message.contains("5")); //$NON-NLS-1$ //$NON-NLS-2$
            assertTrue("Message must contain the decimal positions: " + message, message.contains("2")); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    private void assertDoesNotFit(String value, int length, int fraction) {
        try {
            String digits = getDigits(value, length, fraction);
            fail("Expected an IllegalArgumentException for " + value + " in " + length + ", " + fraction + ", but got: " + digits); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        } catch (IllegalArgumentException e) {
            // Exception seen
        }
    }

    private String getDigits(String value, int length, int fraction) {
        return BigDecimalHelper.getDigits(new BigDecimal(value), length, fraction);
    }
}
