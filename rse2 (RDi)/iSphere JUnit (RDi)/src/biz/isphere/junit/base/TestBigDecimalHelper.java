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
 * Tests the conversion of decimal values to the fixed length text, that the
 * Data Space Editor Designer stores in a data area.
 */
public class TestBigDecimalHelper {

    @Test
    public void testZeroWithNineDecimalPositions() {
        // new BigDecimal("0E-9").toString() is "0E-9"
        assertEquals("000000000000000.000000000", getFixLength("0E-9", 24, 9)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testSmallValue() {
        // new BigDecimal("1.23E-7").toString() is "1.23E-7"
        assertEquals("000000000000000.000000123", getFixLength("1.23E-7", 24, 9)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testPositiveValues() {
        assertEquals("001.25", getFixLength("1.25", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("001.20", getFixLength("1.2", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("123.45", getFixLength("123.45", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("000.00", getFixLength("0", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("12345.", getFixLength("12345", 5, 0)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(".12345", getFixLength("0.12345", 5, 5)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(".5", getFixLength("0.5", 1, 1)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testNegativeValues() {
        assertEquals("-01.25", getFixLength("-1.25", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("-12.34", getFixLength("-12.34", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("-00.01", getFixLength("-0.01", 5, 2)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("-1234.", getFixLength("-1234", 5, 0)); //$NON-NLS-1$ //$NON-NLS-2$
        // the negative sign takes the only position in front of the decimal
        // point
        assertEquals("-.1234", getFixLength("-0.1234", 5, 4)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testNegativeValueWithLengthDigits() {
        // the negative sign needs a position in front of the decimal point
        assertDoesNotFit("-123.45", 5, 2); //$NON-NLS-1$
        assertDoesNotFit("-12345", 5, 0); //$NON-NLS-1$
    }

    @Test
    public void testNegativeValueWithLengthEqualsDecimalPositions() {
        // there is no position in front of the decimal point for the sign
        assertDoesNotFit("-0.01234", 5, 5); //$NON-NLS-1$
        assertDoesNotFit("-0.5", 1, 1); //$NON-NLS-1$
    }

    @Test
    public void testPositiveValueTooLarge() {
        assertDoesNotFit("1234.5", 5, 2); //$NON-NLS-1$
        assertDoesNotFit("1.5", 1, 1); //$NON-NLS-1$
    }

    @Test
    public void testTooManyDecimalPositions() {
        // the value is not rounded
        assertDoesNotFit("1.239", 5, 2); //$NON-NLS-1$
        assertDoesNotFit("1.5", 5, 0); //$NON-NLS-1$
    }

    @Test
    public void testExceptionMessage() {
        try {
            getFixLength("-123.45", 5, 2); //$NON-NLS-1$
            fail("Expected an IllegalArgumentException, because -123.45 does not fit into 5 digits with 2 decimal positions."); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            String message = e.getMessage();
            assertTrue("Message must contain the value: " + message, message.contains("-123.45")); //$NON-NLS-1$ //$NON-NLS-2$
            assertTrue("Message must contain the length: " + message, message.contains("5")); //$NON-NLS-1$ //$NON-NLS-2$
            assertTrue("Message must contain the decimal positions: " + message, message.contains("2")); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    @Test
    public void testRoundTrip() {
        assertRoundTrip("-1.25", 5, 2); //$NON-NLS-1$
        assertRoundTrip("-12.34", 5, 2); //$NON-NLS-1$
        assertRoundTrip("-0.01", 5, 2); //$NON-NLS-1$
        assertRoundTrip("123.45", 5, 2); //$NON-NLS-1$
        assertRoundTrip("0", 5, 2); //$NON-NLS-1$
        assertRoundTrip("-1234", 5, 0); //$NON-NLS-1$
        assertRoundTrip("-0.1234", 5, 4); //$NON-NLS-1$
        assertRoundTrip("0.12345", 5, 5); //$NON-NLS-1$
        assertRoundTrip("0E-9", 24, 9); //$NON-NLS-1$
        assertRoundTrip("1.23E-7", 24, 9); //$NON-NLS-1$
        assertRoundTrip("-99999999999999.999999999", 24, 9); //$NON-NLS-1$
    }

    /**
     * Converts the value to bytes like the Data Space Editor Designer and reads
     * it back with {@link BigDecimalHelper#getFixLength(byte[], int, int)}.
     */
    private void assertRoundTrip(String value, int length, int fraction) {

        BigDecimal expected = new BigDecimal(value);
        byte[] bytes = BigDecimalHelper.getFixLength(expected, length, fraction).replaceAll("\\.", "").getBytes(); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Number of bytes of " + value, length, bytes.length); //$NON-NLS-1$

        BigDecimal actual = new BigDecimal(BigDecimalHelper.getFixLength(bytes, length, fraction));
        assertEquals("Round trip of " + value + ": " + actual, 0, expected.compareTo(actual)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private void assertDoesNotFit(String value, int length, int fraction) {
        try {
            String text = getFixLength(value, length, fraction);
            fail("Expected an IllegalArgumentException for " + value + " in " + length + ", " + fraction + ", but got: " + text); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        } catch (IllegalArgumentException e) {
            // Exception seen
        }
    }

    private String getFixLength(String value, int length, int fraction) {
        return BigDecimalHelper.getFixLength(new BigDecimal(value), length, fraction);
    }
}
