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

import biz.isphere.base.internal.ByteHelper;
import biz.isphere.base.internal.StringHelper;
import biz.isphere.core.dataspaceeditor.CharacterDataAreaConverter;
import biz.isphere.core.dataspaceeditordesigner.model.DDataSpaceValue;
import biz.isphere.core.internal.exception.TextDoesNotFitException;
import biz.isphere.core.internal.exception.UnknownCharacterException;
import biz.isphere.core.internal.exception.ValueTooLargeException;

/**
 * Tests, whether {@link DDataSpaceValue} tells the bytes, that a yes/no field,
 * a text field or a decimal field of the Data Space Editor Designer cannot
 * show, converts text fields as the editor of a character data area, counts the
 * length of a field in bytes, also in mixed, DBCS and Unicode CCSIDs, refuses
 * characters, that the CCSID does not know, and texts and values, that do not
 * fit, and writes decimal fields zoned like an RPG subfield, whatever the
 * CCSID. Offline, no IBM i needed, without a running Eclipse.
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

        assertTrue(isStringRoundTripExact(value, 0, 3));
        // jt400 converts NUL and LF back to the same bytes
        assertTrue(isStringRoundTripExact(value, 3, 2));
        assertTrue(isStringRoundTripExact(value, 5, 2));
        // a text field cuts off NUL and changes LF to CR LF
        assertFalse(value.isStringRoundTripExact("", 3, 2)); //$NON-NLS-1$
        assertFalse(value.isStringRoundTripExact("\r\nA", 5, 2)); //$NON-NLS-1$
        // trailing blanks are filled up
        assertTrue(value.isStringRoundTripExact("AB", 0, 2)); //$NON-NLS-1$
        // beyond the end of the bytes
        assertFalse(value.isStringRoundTripExact("A", 5, 3)); //$NON-NLS-1$
    }

    @Test
    public void testIsStringRoundTripExactInBytes() throws Exception {

        // UTF-16: AB and three blanks
        DDataSpaceValue utf16 = createValue(1200, new CharacterDataAreaConverter(1200).toBytes("AB   ")); //$NON-NLS-1$
        assertTrue(utf16.isStringRoundTripExact("AB", 0, 10)); //$NON-NLS-1$
        assertTrue(utf16.isStringRoundTripExact("AB   ", 0, 10)); //$NON-NLS-1$
        assertFalse(utf16.isStringRoundTripExact("ABC", 0, 10)); //$NON-NLS-1$

        // mixed: two DBCS characters with SO/SI, a letter and three blanks
        CharacterDataAreaConverter mixed = new CharacterDataAreaConverter(5035);
        DDataSpaceValue dbcs = createValue(5035, mixed.toBytes("\u65e5\u672cC   ")); //$NON-NLS-1$
        assertEquals(10, dbcs.getBytes().length);
        assertTrue(dbcs.isStringRoundTripExact("\u65e5\u672cC", 0, 10)); //$NON-NLS-1$
        assertEquals("\u65e5\u672cC", dbcs.trimR(dbcs.getString(0, 10))); //$NON-NLS-1$

        // a trailing tab and a hexadecimal zero give other bytes
        DDataSpaceValue tab = createValue(273, new byte[] { (byte)0xC1, (byte)0xC2, 0x05, 0x40 });
        assertEquals("AB\t ", tab.getString(0, 4)); //$NON-NLS-1$
        assertFalse(tab.isStringRoundTripExact("AB", 0, 4)); //$NON-NLS-1$
        assertTrue(tab.isStringRoundTripExact("AB\t", 0, 4)); //$NON-NLS-1$
        // A NUL B: a text field cuts off the text at the hexadecimal zero
        DDataSpaceValue nul = createValue(273, new byte[] { (byte)0xC1, 0x00, (byte)0xC2, 0x40 });
        assertEquals("A\u0000B ", nul.getString(0, 4)); //$NON-NLS-1$
        assertFalse(nul.isStringRoundTripExact("A", 0, 4)); //$NON-NLS-1$
    }

    @Test
    public void testSetStringInBytes() throws Exception {

        assertSetString(273, "AB", "C1C24040404040404040"); //$NON-NLS-1$ //$NON-NLS-2$
        assertSetString(1200, "ABCDE", "00410042004300440045"); //$NON-NLS-1$ //$NON-NLS-2$
        assertSetString(1200, "AB", "00410042002000200020"); //$NON-NLS-1$ //$NON-NLS-2$
        assertSetString(5035, "\u65e5\u672cC", "0E456245660FC3404040"); //$NON-NLS-1$ //$NON-NLS-2$
        assertSetString(1208, "\u65e5\u672cC", "E697A5E69CAC43202020"); //$NON-NLS-1$ //$NON-NLS-2$
        assertSetString(835, "\u65e5\u672c", "4CC94D7B404040404040"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testTextTooLongIsRefused() throws Exception {

        // field 1 of 10 bytes, field 2 of 4 bytes
        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(5035);
        byte[] bytes = converter.toBytes(StringHelper.getFixLength("", 14)); //$NON-NLS-1$
        DDataSpaceValue value = createValue(5035, bytes.clone());

        try {
            value.setString("\u65e5\u672c\u65e5\u672cC", 0, 10); //$NON-NLS-1$
            fail("TextDoesNotFitException expected."); //$NON-NLS-1$
        } catch (TextDoesNotFitException e) {
            assertEquals(11, e.getNeededBytes());
            assertEquals(10, e.getLength());
        }
        assertArrayEquals(bytes, value.getBytes());

        // fits in bytes, the next field stays unchanged
        value.setString("\u65e5\u672cC", 0, 10); //$NON-NLS-1$
        assertEquals("0E456245660FC3404040", hex(value.getBytes(), 0, 10)); //$NON-NLS-1$
        assertEquals("40404040", hex(value.getBytes(), 10, 4)); //$NON-NLS-1$
    }

    @Test
    public void testTrimR() throws Exception {

        // pure DBCS CCSID: filled up with U+3000
        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(835);
        DDataSpaceValue value = createValue(835, converter.toBytes("\u65e5\u672c", 10)); //$NON-NLS-1$
        assertEquals("\u65e5\u672c\u3000\u3000\u3000", value.getString(0, 10)); //$NON-NLS-1$
        assertEquals("\u65e5\u672c", value.trimR(value.getString(0, 10))); //$NON-NLS-1$
        assertTrue(value.isStringRoundTripExact("\u65e5\u672c", 0, 10)); //$NON-NLS-1$

        // U+3000 stays in a CCSID, that fills up with U+0020
        DDataSpaceValue utf16 = createValue(1200, new byte[4]);
        assertEquals("A\u3000", utf16.trimR("A\u3000 ")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("A", utf16.trimR("A \t")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testBooleanInBytes() throws Exception {

        // UTF-16: the digit needs 2 bytes, a yes/no field has 1 byte
        DDataSpaceValue utf16 = createValue(1200, new byte[] { 0x00, 0x31 });
        try {
            utf16.setBoolean(Boolean.TRUE, 0, 1);
            fail("TextDoesNotFitException expected."); //$NON-NLS-1$
        } catch (TextDoesNotFitException e) {
            assertEquals(2, e.getNeededBytes());
            assertEquals(1, e.getLength());
        }

        // pure DBCS: the CCSID does not know the digit
        DDataSpaceValue dbcs = createValue(835, new byte[] { 0x40, 0x40 });
        try {
            dbcs.setBoolean(Boolean.TRUE, 0, 1);
            fail("UnknownCharacterException expected."); //$NON-NLS-1$
        } catch (UnknownCharacterException e) {
            assertEquals('1', e.getCodePoint());
            assertEquals(835, e.getCcsid());
        }
        assertArrayEquals(new byte[] { 0x40, 0x40 }, dbcs.getBytes());

        // single byte
        DDataSpaceValue value = createValue(273, new byte[] { 0x40 });
        value.setBoolean(Boolean.TRUE, 0, 1);
        assertArrayEquals(new byte[] { (byte)0xF1 }, value.getBytes());
    }

    @Test
    public void testDecimalInBytes() throws Exception {

        // zoned like an RPG subfield: the same bytes in every CCSID
        int[] ccsids = new int[] { 273, 37, 1200, 5035, 62224 };
        for (int ccsid : ccsids) {
            assertDecimalInBytes(Integer.toString(ccsid), createValue(ccsid, newDecimalBuffer()));
        }

        // without converter
        assertDecimalInBytes("no converter", DDataSpaceValue.getCharacterInstance(null, null, newDecimalBuffer())); //$NON-NLS-1$
    }

    @Test
    public void testDecimalTooLargeIsRefused() throws Exception {

        byte[] bytes = newDecimalBuffer();
        DDataSpaceValue value = createValue(273, bytes.clone());

        assertDecimalTooLarge(value, "1234.5"); //$NON-NLS-1$
        assertDecimalTooLarge(value, "-1234.5"); //$NON-NLS-1$
        // too many decimal positions
        assertDecimalTooLarge(value, "1.234"); //$NON-NLS-1$
        assertArrayEquals(bytes, value.getBytes());
    }

    @Test
    public void testIsDecimalRoundTripExact() throws Exception {

        // AAAAAA, 0-150 of older versions of iSphere, zoned -1.50 and 1.50
        // with the sign C, x'9' as sign
        DDataSpaceValue value = createValue(273, ByteHelper.parseHexString("C1C1C1F060F1F5F0F0F0F1F5D0F0F0F1F5C0F0F0F1F590")); //$NON-NLS-1$

        // the old form: RPG reads 1.50, the designer would write F0F0F1F5F0
        assertEquals("1.50", value.getDecimal(3, 5, 2).toPlainString()); //$NON-NLS-1$
        assertFalse(value.isDecimalRoundTripExact(3, 5, 2));

        assertEquals("-1.50", value.getDecimal(8, 5, 2).toPlainString()); //$NON-NLS-1$
        assertTrue(value.isDecimalRoundTripExact(8, 5, 2));

        assertEquals("1.50", value.getDecimal(13, 5, 2).toPlainString()); //$NON-NLS-1$
        assertFalse(value.isDecimalRoundTripExact(13, 5, 2));

        try {
            value.getDecimal(18, 5, 2);
            fail("NumberFormatException expected."); //$NON-NLS-1$
        } catch (NumberFormatException e) {
            // expected
        }
        assertFalse(value.isDecimalRoundTripExact(18, 5, 2));
    }

    @Test
    public void testDefaultCharset() throws Exception {

        // Without converter the default charset of the JVM is used: ASCII only.
        DDataSpaceValue value = DDataSpaceValue.getCharacterInstance(null, null, "10Y AB".getBytes()); //$NON-NLS-1$

        assertTrue(value.isBooleanValue(0, 1));
        assertTrue(value.isBooleanValue(1, 1));
        assertFalse(value.isBooleanValue(2, 1));
        assertFalse(value.isBooleanValue(3, 1));

        assertTrue(value.isStringRoundTripExact("AB", 4, 2)); //$NON-NLS-1$
        assertTrue(value.isStringRoundTripExact(" AB", 3, 3)); //$NON-NLS-1$
        assertFalse(value.isStringRoundTripExact("AB", 3, 3)); //$NON-NLS-1$
        // beyond the end of the bytes
        assertFalse(value.isStringRoundTripExact("AB", 4, 3)); //$NON-NLS-1$

        // filled up to the length in characters, as before
        value.setString("X", 3, 3); //$NON-NLS-1$
        assertArrayEquals("10YX  ".getBytes(), value.getBytes()); //$NON-NLS-1$
        value.setBoolean(Boolean.FALSE, 0, 1);
        assertArrayEquals("00YX  ".getBytes(), value.getBytes()); //$NON-NLS-1$
        assertEquals("X", value.trimR(value.getString(3, 3))); //$NON-NLS-1$
    }

    @Test
    public void testBidiTextAsCharacterEditor() throws Exception {

        // bytes, as the editor of a character data area writes them
        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(424);
        byte[] bytes = converter.toBytes(StringHelper.getFixLength(HEBREW, 20));
        assertEquals(20, bytes.length);

        DDataSpaceValue value = DDataSpaceValue.getCharacterInstance(null, converter, bytes.clone());
        assertEquals(HEBREW, value.trimR(value.getString(0, 20)));
        assertTrue(value.isStringRoundTripExact(HEBREW, 0, 20));
        assertTrue(isStringRoundTripExact(value, 0, 20));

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

    /**
     * Returns 11 bytes: a decimal field of 5 bytes at offset 3, in front and
     * behind bytes of other fields.
     */
    private byte[] newDecimalBuffer() {
        return ByteHelper.parseHexString("AAAAAA4040404040BBBBBB"); //$NON-NLS-1$
    }

    private void assertDecimalInBytes(String message, DDataSpaceValue value) throws Exception {

        value.setDecimal(new BigDecimal("-1.5"), 3, 5, 2); //$NON-NLS-1$
        assertEquals(message, "AAAAAAF0F0F1F5D0BBBBBB", hex(value.getBytes(), 0, 11)); //$NON-NLS-1$
        assertEquals(message, "-1.50", value.getDecimal(3, 5, 2).toPlainString()); //$NON-NLS-1$
        assertTrue(message, value.isDecimalRoundTripExact(3, 5, 2));

        value.setDecimal(new BigDecimal("123.45"), 3, 5, 2); //$NON-NLS-1$
        assertEquals(message, "AAAAAAF1F2F3F4F5BBBBBB", hex(value.getBytes(), 0, 11)); //$NON-NLS-1$
        assertEquals(message, "123.45", value.getDecimal(3, 5, 2).toPlainString()); //$NON-NLS-1$

        // a negative value, that needs all digits
        value.setDecimal(new BigDecimal("-123.40"), 3, 5, 2); //$NON-NLS-1$
        assertEquals(message, "AAAAAAF1F2F3F4D0BBBBBB", hex(value.getBytes(), 0, 11)); //$NON-NLS-1$
        assertEquals(message, "-123.40", value.getDecimal(3, 5, 2).toPlainString()); //$NON-NLS-1$
    }

    private void assertDecimalTooLarge(DDataSpaceValue value, String decimal) throws Exception {
        try {
            value.setDecimal(new BigDecimal(decimal), 3, 5, 2);
            fail("ValueTooLargeException expected for " + decimal); //$NON-NLS-1$
        } catch (ValueTooLargeException e) {
            assertEquals(new BigDecimal(decimal), e.getValue());
        }
    }

    private void assertSetString(int ccsid, String text, String expectedHex) throws Exception {

        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(ccsid);
        byte[] bytes = new byte[14];
        byte[] nextField = converter.toBytes("Z", 4); //$NON-NLS-1$
        System.arraycopy(nextField, 0, bytes, 10, 4);

        DDataSpaceValue value = createValue(ccsid, bytes);
        value.setString(text, 0, 10);
        assertEquals(ccsid + " '" + text + "'", expectedHex, hex(value.getBytes(), 0, 10)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(hex(nextField, 0, 4), hex(value.getBytes(), 10, 4));
        assertEquals(text, value.trimR(value.getString(0, 10)));
        assertTrue(value.isStringRoundTripExact(text, 0, 10));
    }

    /**
     * Returns whether the text of the bytes gives the same bytes.
     */
    private boolean isStringRoundTripExact(DDataSpaceValue value, int offset, int length) {
        return value.isStringRoundTripExact(value.getString(offset, length), offset, length);
    }

    private String hex(byte[] bytes, int offset, int length) {
        StringBuilder buffer = new StringBuilder();
        for (int i = offset; i < offset + length; i++) {
            buffer.append(String.format("%02X", Integer.valueOf(bytes[i] & 0xFF))); //$NON-NLS-1$
        }
        return buffer.toString();
    }

    private DDataSpaceValue createValue(int ccsid, byte[] bytes) throws UnsupportedEncodingException {
        return DDataSpaceValue.getCharacterInstance(null, new CharacterDataAreaConverter(ccsid), bytes);
    }
}
