/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.dataspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.math.BigDecimal;

import org.junit.Test;

import biz.isphere.core.dataspace.DecimalDataAreaValue;

/**
 * Tests the text limit, the text and the commands of decimal data areas.
 * Offline, no IBM i needed.
 */
public class TestDecimalDataAreaValue {

    @Test
    public void testTextLimit() {
        assertEquals("-123.45".length(), DecimalDataAreaValue.getTextLimit(5, 2)); //$NON-NLS-1$
        assertEquals("-12345".length(), DecimalDataAreaValue.getTextLimit(5, 0)); //$NON-NLS-1$
        assertEquals("-0.12345".length(), DecimalDataAreaValue.getTextLimit(5, 5)); //$NON-NLS-1$
        assertEquals("-0.5".length(), DecimalDataAreaValue.getTextLimit(1, 1)); //$NON-NLS-1$
        assertEquals("-999999999999999.999999999".length(), DecimalDataAreaValue.getTextLimit(24, 9)); //$NON-NLS-1$
    }

    @Test
    public void testToText() {
        assertEquals("0.000000000", DecimalDataAreaValue.toText(new BigDecimal("0E-9"))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("0.000000123", DecimalDataAreaValue.toText(new BigDecimal("1.23E-7"))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("-123.45", DecimalDataAreaValue.toText(new BigDecimal("-123.45"))); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull(DecimalDataAreaValue.toText(null));
    }

    @Test
    public void testChangeCommand() {
        assertEquals("QSYS/CHGDTAARA DTAARA(MYLIB/MYDTAARA) VALUE(0.000000000)", //$NON-NLS-1$
            DecimalDataAreaValue.getChangeCommand("MYLIB", "MYDTAARA", new BigDecimal("0E-9"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("QSYS/CHGDTAARA DTAARA(MYLIB/MYDTAARA) VALUE(0.0000001)", //$NON-NLS-1$
            DecimalDataAreaValue.getChangeCommand("MYLIB", "MYDTAARA", new BigDecimal("1E-7"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertEquals("QSYS/CHGDTAARA DTAARA(MYLIB/MYDTAARA) VALUE(-123.45)", //$NON-NLS-1$
            DecimalDataAreaValue.getChangeCommand("MYLIB", "MYDTAARA", new BigDecimal("-123.45"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testCreateCommand() {
        assertEquals("QSYS/CRTDTAARA DTAARA(MYLIB/MYDTAARA) TYPE(*DEC) LEN(24 9) VALUE(0.000000000) TEXT('Customer data') AUT(*LIBCRTAUT)", //$NON-NLS-1$
            DecimalDataAreaValue.getCreateCommand("MYLIB", "MYDTAARA", 24, 9, new BigDecimal("0E-9"), "Customer data", "*LIBCRTAUT")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
    }

    @Test
    public void testCreateCommandWithApostrophe() {
        // CRTDTAARA expects doubled apostrophes, else CPD0020
        assertEquals("QSYS/CRTDTAARA DTAARA(MYLIB/MYDTAARA) TYPE(*DEC) LEN(5 2) VALUE(-123.45) TEXT('Kunde''s Daten') AUT(*LIBCRTAUT)", //$NON-NLS-1$
            DecimalDataAreaValue.getCreateCommand("MYLIB", "MYDTAARA", 5, 2, new BigDecimal("-123.45"), "Kunde's Daten", "*LIBCRTAUT")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
    }

    @Test
    public void testCreateCommandWithEmptyText() {
        assertEquals("QSYS/CRTDTAARA DTAARA(MYLIB/MYDTAARA) TYPE(*DEC) LEN(5 0) VALUE(0) TEXT('') AUT(*LIBCRTAUT)", //$NON-NLS-1$
            DecimalDataAreaValue.getCreateCommand("MYLIB", "MYDTAARA", 5, 0, BigDecimal.ZERO, "", "*LIBCRTAUT")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }
}
