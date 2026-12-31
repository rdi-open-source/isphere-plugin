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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.CharConversionException;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;

import org.junit.Test;

import biz.isphere.base.internal.StringHelper;
import biz.isphere.core.dataspaceeditor.CharacterDataAreaConverter;
import biz.isphere.core.dataspaceeditordesigner.model.DDataSpaceValue;
import biz.isphere.core.internal.exception.UnknownCharacterException;

/**
 * Tests, whether {@link DDataSpaceValue} tells the bytes, that a yes/no field
 * or a text field of the Data Space Editor Designer cannot show, converts text
 * fields as the editor of a character data area and refuses characters, that
 * the CCSID does not know. Offline, no IBM i needed, without Eclipse on the
 * class path.
 */
public class TestDDataSpaceValue {

    // shalom olam 123 abc
    private static final String HEBREW = "\u05e9\u05dc\u05d5\u05dd \u05e2\u05d5\u05dc\u05dd 123 abc"; //$NON-NLS-1$

    @Test
    public void testIsBooleanValue() throws UnsupportedEncodingException {

        // 1, 0, Y, blank, x'00'
        DDataSpaceValue value = createValue(273, new byte[] { (byte)0xF1, (byte)0xF0, (byte)0xE8, 0x40, 0x00 });

        assertTrue(value.isBooleanValue(0, 1));
        assertTrue(value.isBooleanValue(1, 1));
        assertFalse(value.isBooleanValue(2, 1));
        assertFalse(value.isBooleanValue(3, 1));
        assertFalse(value.isBooleanValue(4, 1));
    }

    @Test
    public void testIsStringRoundTripExact() throws UnsupportedEncodingException {

        // ABC, NUL A, LF A
        DDataSpaceValue value = createValue(273, new byte[] { (byte)0xC1, (byte)0xC2, (byte)0xC3, 0x00, (byte)0xC1, 0x25, (byte)0xC1 });

        assertTrue(value.isStringRoundTripExact(0, 3));
        // jt400 converts NUL and LF back to the same bytes; a text field
        // cannot show them, which DataSpaceEditorManager tests
        assertTrue(value.isStringRoundTripExact(3, 2));
        assertTrue(value.isStringRoundTripExact(5, 2));
        // beyond the end of the bytes
        assertFalse(value.isStringRoundTripExact(5, 3));
    }

    @Test
    public void testDefaultCharset() {

        // Without converter the default charset of the JVM is used: ASCII only.
        DDataSpaceValue value = DDataSpaceValue.getCharacterInstance(null, null, "10Y AB".getBytes()); //$NON-NLS-1$

        assertTrue(value.isBooleanValue(0, 1));
        assertTrue(value.isBooleanValue(1, 1));
        assertFalse(value.isBooleanValue(2, 1));
        assertFalse(value.isBooleanValue(3, 1));

        assertTrue(value.isStringRoundTripExact(4, 2));
        assertFalse(value.isStringRoundTripExact(4, 3));
    }

    @Test
    public void testBidiTextAsCharacterEditor() throws Exception {

        // bytes, as the editor of a character data area writes them
        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(424);
        byte[] bytes = converter.toBytes(StringHelper.getFixLength(HEBREW, 20));
        assertEquals(20, bytes.length);

        DDataSpaceValue value = DDataSpaceValue.getCharacterInstance(null, converter, bytes.clone());
        assertEquals(HEBREW, StringHelper.trimR(value.getString(0, 20)));
        assertTrue(value.isStringRoundTripExact(0, 20));

        // the text typed into a field over blanks gives the same bytes
        DDataSpaceValue typed = DDataSpaceValue.getCharacterInstance(null, converter, converter.toBytes(StringHelper.getFixLength("", 20))); //$NON-NLS-1$
        typed.setString(HEBREW, 0, 20);
        assertArrayEquals(bytes, typed.getBytes());
    }

    @Test
    public void testUnknownCharacterIsRefused() throws Exception {

        // ABCD
        byte[] bytes = new byte[] { (byte)0xC1, (byte)0xC2, (byte)0xC3, (byte)0xC4 };
        DDataSpaceValue value = createValue(273, bytes.clone());

        try {
            // Euro sign
            value.setString("A\u20acCD", 0, 4); //$NON-NLS-1$
            fail("UnknownCharacterException expected."); //$NON-NLS-1$
        } catch (UnknownCharacterException e) {
            assertEquals(0x20AC, e.getCodePoint());
            assertEquals(273, e.getCcsid());
            assertNull(e.getFieldLabel());
            assertEquals("Character \u20ac (U+20AC) is not available in CCSID 273.", e.getMessage()); //$NON-NLS-1$
        }
        assertArrayEquals(bytes, value.getBytes());

        // a character, that the CCSID knows
        value.setString("A\u00c4CD", 0, 4); //$NON-NLS-1$
        assertArrayEquals(new byte[] { (byte)0xC1, 0x4A, (byte)0xC3, (byte)0xC4 }, value.getBytes());
    }

    @Test
    public void testFieldMessageWithoutMessages() throws Exception {

        UnknownCharacterException exception = setUnknownCharacter(273, "A\u20acCD"); //$NON-NLS-1$
        UnknownCharacterException fieldException = new UnknownCharacterException("Text", exception); //$NON-NLS-1$
        assertEquals("Text", fieldException.getFieldLabel()); //$NON-NLS-1$
        assertEquals(0x20AC, fieldException.getCodePoint());
        assertEquals(273, fieldException.getCcsid());
        assertSame(exception, fieldException.getCause());
        assertEquals("Field Text: character \u20ac (U+20AC) is not available in CCSID 273. Nothing has been saved.", fieldException.getMessage()); //$NON-NLS-1$

        // variation selector of a copyright sign: code only
        fieldException = new UnknownCharacterException("Text", setUnknownCharacter(273, "\u00a9\ufe0f")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Field Text: character U+FE0F is not available in CCSID 273. Nothing has been saved.", fieldException.getMessage()); //$NON-NLS-1$
    }

    @Test
    public void testCcsidWithoutJavaEncoding() throws Exception {

        // jt400 knows no Java name of the encoding of CCSID 1155
        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(1155);
        DDataSpaceValue value = DDataSpaceValue.getCharacterInstance(null, converter, converter.toBytes("ABCD")); //$NON-NLS-1$

        assertEquals("ABCD", value.getString(0, 4)); //$NON-NLS-1$
        value.setString("WXYZ", 0, 4); //$NON-NLS-1$
        assertArrayEquals(new byte[] { (byte)0xE6, (byte)0xE7, (byte)0xE8, (byte)0xE9 }, value.getBytes());
    }

    @Test
    public void testDecimalWithBidiStringType() throws Exception {

        DDataSpaceValue value = createValue(62224, new byte[7]);

        value.setDecimal(new BigDecimal("-123.45"), 0, 7, 2); //$NON-NLS-1$
        assertEquals(new BigDecimal("-123.45"), value.getDecimal(0, 7, 2)); //$NON-NLS-1$
    }

    private UnknownCharacterException setUnknownCharacter(int ccsid, String text) throws UnsupportedEncodingException, CharConversionException {

        DDataSpaceValue value = createValue(ccsid, new CharacterDataAreaConverter(ccsid).toBytes(StringHelper.getFixLength("", text.length()))); //$NON-NLS-1$
        try {
            value.setString(text, 0, text.length());
        } catch (UnknownCharacterException e) {
            return e;
        }

        fail("UnknownCharacterException expected: " + text); //$NON-NLS-1$
        return null;
    }

    private DDataSpaceValue createValue(int ccsid, byte[] bytes) throws UnsupportedEncodingException {
        return DDataSpaceValue.getCharacterInstance(null, new CharacterDataAreaConverter(ccsid), bytes);
    }
}
