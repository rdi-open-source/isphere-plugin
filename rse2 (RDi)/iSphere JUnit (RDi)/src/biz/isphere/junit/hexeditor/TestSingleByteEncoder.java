/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.hexeditor;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import biz.isphere.core.swt.widgets.hexeditor.HexText.SingleByteEncoder;

/**
 * Tests, which characters the char column of the hex editor takes: only a
 * character, that gives exactly one byte of the character set. Before, a
 * character, that the character set does not know, was written as the low byte
 * of its code, e.g. x'AC' for the Euro sign in Cp273, and of a character of
 * more bytes only the first byte was written (plan review 1, finding 1.2).
 * Offline, without a display.
 */
public class TestSingleByteEncoder {

    @Test
    public void testSingleByteCharsets() {

        SingleByteEncoder cp273 = new SingleByteEncoder("Cp273"); //$NON-NLS-1$
        assertEquals("Cp273", cp273.getCharsetName()); //$NON-NLS-1$
        assertEquals(0xC1, cp273.toByte('A'));
        assertEquals(0x4A, cp273.toByte('\u00c4'));
        // Euro sign: unknown in 273
        assertEquals(SingleByteEncoder.REFUSED, cp273.toByte('\u20ac'));

        SingleByteEncoder cp1141 = new SingleByteEncoder("Cp1141"); //$NON-NLS-1$
        assertEquals(0x9F, cp1141.toByte('\u20ac'));
        // right single quotation mark: unknown in 1141
        assertEquals(SingleByteEncoder.REFUSED, cp1141.toByte('\u2019'));
    }

    @Test
    public void testMultiByteCharsets() {

        // umlaut: 2 bytes in UTF-8
        SingleByteEncoder utf8 = new SingleByteEncoder("UTF-8"); //$NON-NLS-1$
        assertEquals(0x41, utf8.toByte('A'));
        assertEquals(SingleByteEncoder.REFUSED, utf8.toByte('\u00e4'));

        // DBCS character with SO and SI in Cp930, a letter is one byte
        SingleByteEncoder cp930 = new SingleByteEncoder("Cp930"); //$NON-NLS-1$
        assertEquals(SingleByteEncoder.REFUSED, cp930.toByte('\u65e5'));
        assertEquals(1, cp930.toBytes("A").length); //$NON-NLS-1$
    }

    @Test
    public void testSurrogates() {

        // SWT passes one char per key event: a single half is never one byte
        SingleByteEncoder utf8 = new SingleByteEncoder("UTF-8"); //$NON-NLS-1$
        assertEquals(SingleByteEncoder.REFUSED, utf8.toByte('\ud83d'));
        assertEquals(SingleByteEncoder.REFUSED, utf8.toByte('\ude00'));
        // the encoder is usable after a refused character
        assertEquals(0x42, utf8.toByte('B'));
    }

    @Test
    public void testText() {

        SingleByteEncoder cp273 = new SingleByteEncoder("Cp273"); //$NON-NLS-1$
        assertArrayEquals(new byte[] { (byte)0xC1, (byte)0xC2, 0x40 }, cp273.toBytes("AB ")); //$NON-NLS-1$
        assertEquals(0, cp273.toBytes("").length); //$NON-NLS-1$
        assertEquals(-1, cp273.indexOfRefusedCharacter("AB ")); //$NON-NLS-1$

        assertNull(cp273.toBytes("A\u20acB")); //$NON-NLS-1$
        assertEquals(1, cp273.indexOfRefusedCharacter("A\u20acB")); //$NON-NLS-1$
        // grinning face: refused at the high half
        assertEquals(1, cp273.indexOfRefusedCharacter("A\ud83d\ude00")); //$NON-NLS-1$
    }
}
