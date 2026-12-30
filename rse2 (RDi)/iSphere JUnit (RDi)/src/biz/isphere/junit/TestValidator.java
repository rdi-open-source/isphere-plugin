/*******************************************************************************
 * Copyright (c) project_year-2018 project_team
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import biz.isphere.core.internal.Validator;

public class TestValidator {

    @Test
    public void testNameInstanceWithoutCcsid() throws Exception {

        try {
            Validator.getNameInstance(null);
            fail("Expected an IllegalArgumentEception due to nissing ccsid.");
        } catch (IllegalArgumentException e) {
            // Exception seen
        }
    }

    @Test
    public void testNameInstanceWithCcsid() throws Exception {

        Validator nameValidator = Validator.getNameInstance(Integer.valueOf(1141));

        boolean isValid = false;

        isValid = nameValidator.validate("");
        assertFalse("isValid must be false, because 'name' is empty", isValid);

        isValid = nameValidator.validate("F:OO");
        assertFalse("isValid must be false, because of ivalid character ':'", isValid);

        isValid = nameValidator.validate("*FOO");
        assertFalse("isValid must be false, because of invalid character '*'", isValid);

        // German special characters
        isValid = nameValidator.validate("FOO$§#");
        assertTrue("isValid must be true, because 'name' is valid", isValid);

        // US special characters, but German validator
        isValid = nameValidator.validate("FOO$@#");
        assertFalse("isValid must be false, because of invalid character '@'", isValid);

        nameValidator = Validator.getNameInstance(37);

        // US special characters
        isValid = nameValidator.validate("FOO$@#");
        assertTrue("isValid must be true, because 'name' is valid", isValid);
    }

    @Test
    public void testLibraryNameInstanceWithoutCcsid() throws Exception {

        try {
            Validator.getLibraryNameInstance(null);
            fail("Expected an IllegalArgumentEception due to nissing ccsid.");
        } catch (IllegalArgumentException e) {
            // Exception seen
        }
    }

    @Test
    public void testLibraryNameInstanceWithCcsid() throws Exception {

        Validator libraryNameValidator = Validator.getLibraryNameInstance(Integer.valueOf(1141));

        boolean isValid = false;

        isValid = libraryNameValidator.validate("");
        assertFalse("isValid must be false, because 'name' is empty", isValid);

        isValid = libraryNameValidator.validate("F:OO");
        assertFalse("isValid must be false, because of ivalid character ':'", isValid);

        isValid = libraryNameValidator.validate("*FOO");
        assertFalse("isValid must be false, because of invalid character '*'", isValid);

        // German special characters
        isValid = libraryNameValidator.validate("FOO$§#");
        assertTrue("isValid must be true, because 'name' is valid", isValid);

        // US special characters, but German validator
        isValid = libraryNameValidator.validate("FOO$@#");
        assertFalse("isValid must be true, because of invalid character '@'", isValid);

        libraryNameValidator = Validator.getLibraryNameInstance(Integer.valueOf(37));

        // US special characters
        isValid = libraryNameValidator.validate("FOO$@#");
        assertTrue("isValid must be true, because 'name' is valid", isValid);
    }

    @Test
    public void testLibraryNameInstanceWithCcsidAndWithSpecialValues() throws Exception {

        Validator libraryNameValidator = Validator.getLibraryNameInstance(Integer.valueOf(1141), "*LIBL", "*CURLIB");

        boolean isValid = false;

        isValid = libraryNameValidator.validate("*LIBL");
        assertTrue("isValid must be true, because '*LIBL' is valid", isValid);

        libraryNameValidator = Validator.getLibraryNameInstance(Integer.valueOf(37), "*LIBL", "*CURLIB");

        isValid = libraryNameValidator.validate("*CURLIB");
        assertTrue("isValid must be true, because '*CURLIB' is valid", isValid);

        isValid = libraryNameValidator.validate("*ALLUSR");
        assertFalse("isValid must be false, because '*ALLUSR' is invalid", isValid);
    }

    @Test
    public void testDecimalInstanceWithSign() throws Exception {

        Validator decimalValidator = Validator.getDecimalInstance(5, 2, true);

        assertTrue("isValid must be true, because the sign is no digit", decimalValidator.validate("-123.45"));
        assertTrue("isValid must be true, because the sign is no digit", decimalValidator.validate("+123.45"));
        assertTrue("isValid must be true, because '123.45' is valid", decimalValidator.validate("123.45"));
        assertFalse("isValid must be false, because the sign must be the first character", decimalValidator.validate("1-23.45"));

        decimalValidator = Validator.getDecimalInstance(5, 2, false);

        assertFalse("isValid must be false, because negative values are not allowed", decimalValidator.validate("-1.25"));
        assertTrue("isValid must be true, because '+1.25' is valid", decimalValidator.validate("+1.25"));
    }

    @Test
    public void testDecimalInstanceWithLeadingZeros() throws Exception {

        Validator decimalValidator = Validator.getDecimalInstance(5, 2, true);

        assertTrue("isValid must be true, because leading zeros are no digits", decimalValidator.validate("000123.45"));
        assertTrue("isValid must be true, because leading zeros are no digits", decimalValidator.validate("-0001.25"));
        assertTrue("isValid must be true, because '0.5' is valid", decimalValidator.validate("0.5"));
        assertTrue("isValid must be true, because '100.5' is valid", decimalValidator.validate("100.5"));
        assertFalse("isValid must be false, because '1000.5' has 4 digits in front of the decimal point", decimalValidator.validate("1000.5"));
    }

    @Test
    public void testDecimalInstanceWithLengthEqualsDecimalPositions() throws Exception {

        Validator decimalValidator = Validator.getDecimalInstance(5, 5, true);

        assertTrue("isValid must be true, because the leading zero is no digit", decimalValidator.validate("0.12345"));
        assertTrue("isValid must be true, because '.12345' is valid", decimalValidator.validate(".12345"));
        assertTrue("isValid must be true, because '-0.12345' is valid", decimalValidator.validate("-0.12345"));
        assertFalse("isValid must be false, because there is no digit in front of the decimal point", decimalValidator.validate("1.2345"));
        assertFalse("isValid must be false, because '0.123456' has 6 decimal positions", decimalValidator.validate("0.123456"));

        decimalValidator = Validator.getDecimalInstance(1, 1, true);

        assertTrue("isValid must be true, because '0.5' is valid", decimalValidator.validate("0.5"));
        assertTrue("isValid must be true, because '-0.5' is valid", decimalValidator.validate("-0.5"));
        assertFalse("isValid must be false, because there is no digit in front of the decimal point", decimalValidator.validate("1.5"));
    }

    @Test
    public void testDecimalInstanceWithoutDigits() throws Exception {

        Validator decimalValidator = Validator.getDecimalInstance(5, 2, true);

        assertFalse("isValid must be false, because '-' has no digit", decimalValidator.validate("-"));
        assertFalse("isValid must be false, because '+' has no digit", decimalValidator.validate("+"));
        assertFalse("isValid must be false, because '.' has no digit", decimalValidator.validate("."));
        assertFalse("isValid must be false, because '-.' has no digit", decimalValidator.validate("-."));
        assertFalse("isValid must be false, because '+.' has no digit", decimalValidator.validate("+."));
    }

    @Test
    public void testDecimalInstanceWithTooManyDigits() throws Exception {

        Validator decimalValidator = Validator.getDecimalInstance(5, 2, true);

        assertTrue("isValid must be true, because '-999.99' is valid", decimalValidator.validate("-999.99"));
        assertFalse("isValid must be false, because '1234.5' has 4 digits in front of the decimal point", decimalValidator.validate("1234.5"));
        assertFalse("isValid must be false, because '-1234' has 4 digits in front of the decimal point", decimalValidator.validate("-1234"));
        assertFalse("isValid must be false, because '1.234' has 3 decimal positions", decimalValidator.validate("1.234"));
        assertFalse("isValid must be false, because '1.2.3' has two decimal points", decimalValidator.validate("1.2.3"));

        decimalValidator = Validator.getDecimalInstance(5, 0, true);

        assertTrue("isValid must be true, because '-12345' is valid", decimalValidator.validate("-12345"));
        assertFalse("isValid must be false, because '123456' has 6 digits", decimalValidator.validate("123456"));
        assertFalse("isValid must be false, because there are no decimal positions", decimalValidator.validate("1.5"));

        decimalValidator = Validator.getDecimalInstance(24, 9, true);

        assertTrue("isValid must be true, because '0.000000000' is valid", decimalValidator.validate("0.000000000"));
        assertTrue("isValid must be true, because '-0.000000001' is valid", decimalValidator.validate("-0.000000001"));
        assertTrue("isValid must be true, because the value has 24 digits", decimalValidator.validate("-999999999999999.999999999"));
    }

    @Test
    public void testIntegerInstance() throws Exception {

        Validator integerValidator = Validator.getIntegerInstance(2);

        assertTrue("isValid must be true, because leading zeros are no digits", integerValidator.validate("007"));
        assertEquals(7, integerValidator.getIntegerValue());
        assertTrue("isValid must be true, because '+5' is valid", integerValidator.validate("+5"));
        assertFalse("isValid must be false, because '+' has no digit", integerValidator.validate("+"));
        assertFalse("isValid must be false, because negative values are not allowed", integerValidator.validate("-5"));
        assertFalse("isValid must be false, because '100' has 3 digits", integerValidator.validate("100"));
        assertFalse("isValid must be false, because there are no decimal positions", integerValidator.validate("1.5"));
    }

}
