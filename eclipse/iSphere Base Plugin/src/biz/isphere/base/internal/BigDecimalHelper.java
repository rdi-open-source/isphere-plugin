/*******************************************************************************
 * Copyright (c) 2012-2014 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.base.internal;

import java.math.BigDecimal;

import biz.isphere.base.Messages;

public final class BigDecimalHelper {

    public static String getFixLength(byte[] bytes, int length, int fraction) {
        String value = new String(bytes);
        String strDigits = value.substring(0, length - fraction);
        String strFraction = value.substring(length - fraction);
        return strDigits + "." + strFraction; //$NON-NLS-1$
    }

    /**
     * Returns a decimal value as text of fixed length, e.g. <code>001.25</code>
     * for 1.25 with length 5 and 2 decimal positions. The text has
     * <code>length</code> digits and a decimal point. A negative sign takes the
     * place of the first digit: <code>-01.25</code>.
     *
     * @param decimal - decimal value
     * @param length - total number of digits
     * @param fraction - number of decimal positions
     * @return the value as text in the form <code>IIII.FF</code>
     * @throws IllegalArgumentException, if the value has more decimal positions
     *         than <code>fraction</code> or does not fit into
     *         <code>length</code> digits, the negative sign included
     */
    public static String getFixLength(BigDecimal decimal, int length, int fraction) {

        BigDecimal value;
        try {
            value = decimal.setScale(fraction);
        } catch (ArithmeticException e) {
            throw produceDoesNotFitException(decimal, length, fraction);
        }

        String[] parts = value.abs().toPlainString().split("\\."); //$NON-NLS-1$
        String strDigits = removeLeadingZeros(parts[0]);
        String strFraction = ""; //$NON-NLS-1$
        if (parts.length > 1) {
            strFraction = parts[1];
        }

        int integerPositions = length - fraction;
        if (value.signum() < 0) {
            // The negative sign needs a position in front of the decimal point.
            integerPositions--;
        }

        if (strDigits.length() > integerPositions) {
            throw produceDoesNotFitException(decimal, length, fraction);
        }

        strDigits = StringHelper.getFixLengthLeading(strDigits, integerPositions, "0"); //$NON-NLS-1$
        if (value.signum() < 0) {
            strDigits = "-" + strDigits; //$NON-NLS-1$
        }

        String decimalValue = strDigits + "." + strFraction; //$NON-NLS-1$

        return decimalValue;
    }

    private static String removeLeadingZeros(String digits) {

        int start = 0;
        while (start < digits.length() && digits.charAt(start) == '0') {
            start++;
        }

        return digits.substring(start);
    }

    private static IllegalArgumentException produceDoesNotFitException(BigDecimal decimal, int length, int fraction) {
        return new IllegalArgumentException(Messages.bind(Messages.Value_A_does_not_fit_into_B_digits_with_C_decimal_positions,
            new Object[] { decimal.toPlainString(), Integer.toString(length), Integer.toString(fraction) }));
    }
}
