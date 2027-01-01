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

    /**
     * Returns the digits of a decimal value without sign and without decimal
     * point, filled up with zeros in front to <code>length</code> digits, e.g.
     * <code>00125</code> for 1.25 and for -1.25 with length 5 and 2 decimal
     * positions.
     *
     * @param decimal - decimal value
     * @param length - total number of digits
     * @param fraction - number of decimal positions
     * @return <code>length</code> digits
     * @throws IllegalArgumentException, if the value has more decimal positions
     *         than <code>fraction</code> or more digits than
     *         <code>length</code>
     */
    public static String getDigits(BigDecimal decimal, int length, int fraction) {

        BigDecimal value;
        try {
            value = decimal.setScale(fraction);
        } catch (ArithmeticException e) {
            throw produceDoesNotFitException(decimal, length, fraction);
        }

        String digits = value.abs().unscaledValue().toString();
        if (digits.length() > length) {
            throw produceDoesNotFitException(decimal, length, fraction);
        }

        return StringHelper.getFixLengthLeading(digits, length, "0"); //$NON-NLS-1$
    }

    private static IllegalArgumentException produceDoesNotFitException(BigDecimal decimal, int length, int fraction) {
        return new IllegalArgumentException(Messages.bind(Messages.Value_A_does_not_fit_into_B_digits_with_C_decimal_positions,
            new Object[] { decimal.toPlainString(), Integer.toString(length), Integer.toString(fraction) }));
    }
}
