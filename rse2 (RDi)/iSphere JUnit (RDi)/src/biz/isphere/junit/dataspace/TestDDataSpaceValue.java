/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.dataspace;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.UnsupportedEncodingException;

import org.junit.Test;

import biz.isphere.core.dataspaceeditordesigner.model.DDataSpaceValue;

/**
 * Tests, whether {@link DDataSpaceValue} tells the bytes, that a yes/no field
 * or a text field of the Data Space Editor Designer cannot show. Offline, no
 * IBM i needed.
 */
public class TestDDataSpaceValue {

    private static final String CP273 = "Cp273"; //$NON-NLS-1$

    @Test
    public void testIsBooleanValue() throws UnsupportedEncodingException {

        // 1, 0, Y, blank, x'00'
        DDataSpaceValue value = createValue(CP273, new byte[] { (byte)0xF1, (byte)0xF0, (byte)0xE8, 0x40, 0x00 });

        assertTrue(value.isBooleanValue(0, 1));
        assertTrue(value.isBooleanValue(1, 1));
        assertFalse(value.isBooleanValue(2, 1));
        assertFalse(value.isBooleanValue(3, 1));
        assertFalse(value.isBooleanValue(4, 1));
    }

    @Test
    public void testIsStringRoundTripExact() throws UnsupportedEncodingException {

        // ABC, NUL A, LF A
        DDataSpaceValue value = createValue(CP273, new byte[] { (byte)0xC1, (byte)0xC2, (byte)0xC3, 0x00, (byte)0xC1, 0x25, (byte)0xC1 });

        assertTrue(value.isStringRoundTripExact(0, 3));
        // jt400 converts NUL and LF back to the same bytes; a text field
        // cannot show them, which DataSpaceEditorManager tests
        assertTrue(value.isStringRoundTripExact(3, 2));
        assertTrue(value.isStringRoundTripExact(5, 2));
        // beyond the end of the bytes
        assertFalse(value.isStringRoundTripExact(5, 3));
    }

    @Test
    public void testDefaultCharset() throws UnsupportedEncodingException {

        // Without encoding the default charset of the JVM is used: ASCII only.
        DDataSpaceValue value = createValue(null, "10Y AB".getBytes()); //$NON-NLS-1$

        assertTrue(value.isBooleanValue(0, 1));
        assertTrue(value.isBooleanValue(1, 1));
        assertFalse(value.isBooleanValue(2, 1));
        assertFalse(value.isBooleanValue(3, 1));

        assertTrue(value.isStringRoundTripExact(4, 2));
        assertFalse(value.isStringRoundTripExact(4, 3));
    }

    private DDataSpaceValue createValue(String encoding, byte[] bytes) throws UnsupportedEncodingException {
        return DDataSpaceValue.getCharacterInstance(null, encoding, bytes);
    }
}
