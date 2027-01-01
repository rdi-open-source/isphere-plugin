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
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import com.ibm.as400.access.AS400BidiTransform;
import com.ibm.as400.access.ConverterImplRemote;

import biz.isphere.core.dataspaceeditor.CharacterDataAreaConverter;
import biz.isphere.core.internal.exception.TextDoesNotFitException;

/**
 * Tests the converter of the text of character data areas: bidi CCSIDs as in
 * the editor of the object of the IBM i, characters and bytes, that the CCSID
 * does not know, and the bytes of a field, counted in bytes, also in mixed,
 * DBCS and Unicode CCSIDs. Offline, no IBM i needed.
 */
public class TestCharacterDataAreaConverter {

    // shalom olam 123 abc
    private static final String HEBREW = "\u05e9\u05dc\u05d5\u05dd \u05e2\u05d5\u05dc\u05dd 123 abc"; //$NON-NLS-1$

    // marhaban bialealam
    private static final String ARABIC = "\u0645\u0631\u062d\u0628\u0627 \u0628\u0627\u0644\u0639\u0627\u0644\u0645"; //$NON-NLS-1$

    // salam 123, with lam alef
    private static final String ARABIC_LAM_ALEF = "\u0633\u0644\u0627\u0645 123"; //$NON-NLS-1$

    // alef beh jeem dal
    private static final String ARABIC_LETTERS = "\u0627\u0628\u062c\u062f"; //$NON-NLS-1$

    @Test
    public void testBidiTextAsObjectTab() throws Exception {
        assertSameAsObjectTab(424, HEBREW);
        assertSameAsObjectTab(420, ARABIC);
        assertSameAsObjectTab(420, ARABIC_LAM_ALEF);
        assertSameAsObjectTab(420, ARABIC_LETTERS);
    }

    @Test
    public void testUnknownCharacters() throws Exception {
        for (int ccsid : new int[] { 273, 1141, 37 }) {
            CharacterDataAreaConverter converter = new CharacterDataAreaConverter(ccsid);
            // right single quotation mark and L with stroke become x'3F'
            assertEquals(0, converter.indexOfUnknownCharacter("\u2019")); //$NON-NLS-1$
            assertEquals(3, converter.indexOfUnknownCharacter("ABC\u0141")); //$NON-NLS-1$
            assertEquals(-1, converter.indexOfUnknownCharacter("O'NEIL'S ABC 123")); //$NON-NLS-1$
        }

        // Euro sign: x'3F' in 273 and 37, x'9F' in 1141
        assertEquals(0, new CharacterDataAreaConverter(273).indexOfUnknownCharacter("\u20ac")); //$NON-NLS-1$
        assertEquals(0, new CharacterDataAreaConverter(37).indexOfUnknownCharacter("\u20ac")); //$NON-NLS-1$
        assertEquals(-1, new CharacterDataAreaConverter(1141).indexOfUnknownCharacter("\u20ac\u00e4\u00f6\u00fc\u00df")); //$NON-NLS-1$
    }

    @Test
    public void testSilentlyChangedCharactersAreUnknown() throws Exception {
        // full width digit one becomes "1" in 1141
        assertEquals(1, new CharacterDataAreaConverter(1141).indexOfUnknownCharacter("1\uff11")); //$NON-NLS-1$
        // D with stroke becomes eth in 273
        assertEquals(0, new CharacterDataAreaConverter(273).indexOfUnknownCharacter("\u0110")); //$NON-NLS-1$
        // alef with hamza below becomes alef in 420
        assertEquals(0, new CharacterDataAreaConverter(420).indexOfUnknownCharacter("\u0625\u0644\u0649")); //$NON-NLS-1$
    }

    @Test
    public void testBidiLettersAreKnown() throws Exception {
        CharacterDataAreaConverter hebrew = new CharacterDataAreaConverter(424);
        for (char c = '\u05d0'; c <= '\u05ea'; c++) {
            assertEquals("U+" + Integer.toHexString(c), -1, hebrew.indexOfUnknownCharacter(String.valueOf(c))); //$NON-NLS-1$
        }
        assertEquals(-1, hebrew.indexOfUnknownCharacter(HEBREW));

        // beh
        assertEquals(-1, new CharacterDataAreaConverter(420).indexOfUnknownCharacter("\u0628")); //$NON-NLS-1$
        assertEquals(-1, new CharacterDataAreaConverter(420).indexOfUnknownCharacter(ARABIC_LETTERS));
    }

    @Test
    public void testSurrogatePairs() throws Exception {
        CharacterDataAreaConverter utf8 = new CharacterDataAreaConverter(1208);
        // grinning face: one character of two chars
        assertEquals(-1, utf8.indexOfUnknownCharacter("A\ud83d\ude00")); //$NON-NLS-1$
        // a single high half throws in jt400 and is unknown
        assertEquals(1, utf8.indexOfUnknownCharacter("A\ud83d")); //$NON-NLS-1$
        assertEquals(1, utf8.indexOfUnknownCharacter("A\ud83dB")); //$NON-NLS-1$

        // index of the first char of the pair
        assertEquals(2, new CharacterDataAreaConverter(1141).indexOfUnknownCharacter("AB\ud83d\ude00")); //$NON-NLS-1$
    }

    @Test
    public void testUndefinedBytes() throws Exception {
        assertFalse(isRoundTripExact(424, (byte)0x70));
        assertFalse(isRoundTripExact(420, (byte)0x53));
        assertTrue(isRoundTripExact(424, (byte)0x41));

        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(1141);
        byte[] allBytes = new byte[256];
        for (int i = 0; i < allBytes.length; i++) {
            allBytes[i] = (byte)i;
        }
        assertTrue(converter.isRoundTripExact(converter.toText(allBytes), allBytes));
    }

    @Test
    public void testCcsid() throws Exception {
        assertEquals(1141, new CharacterDataAreaConverter(1141).getCcsid());
    }

    @Test
    public void testPartOfTheBytes() throws Exception {
        assertPartSameAsWhole(424, HEBREW);
        assertPartSameAsWhole(273, "Gr\u00fc\u00dfe 123"); //$NON-NLS-1$
    }

    @Test
    public void testPartBeyondTheEnd() throws Exception {
        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(424);
        byte[] bytes = converter.toBytes("ABCDEF"); //$NON-NLS-1$

        try {
            converter.toText(bytes, 4, 4);
            fail("ArrayIndexOutOfBoundsException expected."); //$NON-NLS-1$
        } catch (ArrayIndexOutOfBoundsException e) {
            // expected
        }

    }

    @Test
    public void testFieldBytesOfSingleByteCcsid() throws Exception {
        assertFieldBytes(273, "AB", 10, "C1C2" + repeat("40", 8)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertFieldBytes(273, "ABCDEFGHIJ", 10, "C1C2C3C4C5C6C7C8C9D1"); //$NON-NLS-1$ //$NON-NLS-2$
        assertFieldBytes(273, "", 3, "404040"); //$NON-NLS-1$ //$NON-NLS-2$
        assertTooLong(273, "ABCDEFGHIJK", 10, 11); //$NON-NLS-1$
    }

    @Test
    public void testFieldBytesOfUnicodeCcsid() throws Exception {
        assertFieldBytes(1200, "ABCDE", 10, "00410042004300440045"); //$NON-NLS-1$ //$NON-NLS-2$
        assertFieldBytes(1200, "AB", 10, "00410042" + repeat("0020", 3)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertTooLong(1200, "ABCDEF", 10, 12); //$NON-NLS-1$
        // one byte is left, the blank needs two
        assertRestNotFillable(1200, "AB", 5, 4); //$NON-NLS-1$

        // UTF-8: two DBCS characters of three bytes and a letter
        assertFieldBytes(1208, "\u65e5\u672cC", 10, "E697A5E69CAC43202020"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testFieldBytesOfMixedCcsid() throws Exception {
        // SO, two DBCS characters, SI, a letter and three SBCS blanks
        assertFieldBytes(5035, "\u65e5\u672cC", 10, "0E456245660FC3404040"); //$NON-NLS-1$ //$NON-NLS-2$
        assertTooLong(5035, "\u65e5\u672c\u65e5\u672cC", 10, 11); //$NON-NLS-1$

        // CCSID 5026 of the test of the user interface: 8 bytes and exactly 10
        // bytes
        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(5026);
        byte[] twoKanji = converter.toBytes("XY\u65e5\u672c", 10); //$NON-NLS-1$
        assertEquals(hex(converter.toBytes("XY\u65e5\u672c")) + "4040", hex(twoKanji)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(8, converter.toBytes("XY\u65e5\u672c").length); //$NON-NLS-1$
        byte[] threeKanji = converter.toBytes("AB\u65e5\u672c\u65e5", 10); //$NON-NLS-1$
        assertArrayEquals(converter.toBytes("AB\u65e5\u672c\u65e5"), threeKanji); //$NON-NLS-1$
        assertTooLong(5026, "ABC\u65e5\u672c\u65e5", 10, 11); //$NON-NLS-1$
    }

    @Test
    public void testFieldBytesOfPureDbcsCcsid() throws Exception {
        // the blank of a pure DBCS CCSID is U+3000
        assertFieldBytes(835, "\u65e5\u672c", 10, "4CC94D7B" + repeat("4040", 3)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertFieldBytes(300, "\u65e5\u672c", 10, "45624566" + repeat("4040", 3)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertFieldBytes(4396, "\u65e5\u672c", 10, "45624566" + repeat("4040", 3)); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertRestNotFillable(835, "\u65e5\u672c", 5, 4); //$NON-NLS-1$
    }

    @Test
    public void testBlankCharacter() throws Exception {
        assertEquals(" ", new CharacterDataAreaConverter(273).getBlankCharacter()); //$NON-NLS-1$
        assertEquals(" ", new CharacterDataAreaConverter(1200).getBlankCharacter()); //$NON-NLS-1$
        assertEquals(" ", new CharacterDataAreaConverter(5035).getBlankCharacter()); //$NON-NLS-1$
        assertEquals("\u3000", new CharacterDataAreaConverter(835).getBlankCharacter()); //$NON-NLS-1$
        assertEquals("\u3000", new CharacterDataAreaConverter(300).getBlankCharacter()); //$NON-NLS-1$

        // neither U+0020 nor U+3000: the bytes cannot be filled up
        CharacterDataAreaConverter noBlank = new CharacterDataAreaConverter(953);
        assertNull(noBlank.getBlankCharacter());
        assertRestNotFillable(953, "", 2, 0); //$NON-NLS-1$
    }

    @Test
    public void testFieldBytesOfBidiCcsidAsWholeText() throws Exception {
        // filled up in bytes as the editor of a character data area fills up
        // the text with blanks
        assertFieldBytesAsWholeText(424, HEBREW, 30);
        assertFieldBytesAsWholeText(424, "AB \u05e9\u05dc\u05d5\u05dd", 20); //$NON-NLS-1$
        assertFieldBytesAsWholeText(420, ARABIC, 30);
        assertFieldBytesAsWholeText(420, ARABIC_LAM_ALEF, 20);
        assertFieldBytesAsWholeText(273, "Gr\u00fc\u00dfe 123", 20); //$NON-NLS-1$
    }

    @Test
    public void testMultiByteCharacters() throws Exception {
        CharacterDataAreaConverter mixed = new CharacterDataAreaConverter(5035);
        assertEquals(-1, mixed.indexOfMultiByteCharacter("ABC 123")); //$NON-NLS-1$
        assertEquals(1, mixed.indexOfMultiByteCharacter("A\u65e5BC")); //$NON-NLS-1$
        // SO, two bytes, SI
        assertEquals(4, mixed.getByteCount(0x65E5));
        assertEquals(1, mixed.getByteCount('A'));

        CharacterDataAreaConverter utf8 = new CharacterDataAreaConverter(1208);
        assertEquals(-1, utf8.indexOfMultiByteCharacter("ABC")); //$NON-NLS-1$
        assertEquals(2, utf8.indexOfMultiByteCharacter("AB\u00e4")); //$NON-NLS-1$
        assertEquals(2, utf8.getByteCount(0xE4));
        // grinning face: 4 bytes for two chars
        assertEquals(1, utf8.indexOfMultiByteCharacter("A\ud83d\ude00")); //$NON-NLS-1$
        // a single half of a surrogate pair cannot be converted
        assertEquals(Integer.MAX_VALUE, utf8.getByteCount(0xD83D));

        // one byte per character in a single byte CCSID, also bidi
        assertEquals(-1, new CharacterDataAreaConverter(1141).indexOfMultiByteCharacter("\u20ac\u00e4\u00f6\u00fc\u00df")); //$NON-NLS-1$
        assertEquals(-1, new CharacterDataAreaConverter(420).indexOfMultiByteCharacter(ARABIC_LAM_ALEF));
    }

    /**
     * Converts the text to bytes as the editor of the object of the IBM i does
     * (jt400 DataAreaImplRemote) and checks, that the converter reads the same
     * text and writes the same bytes, unchanged and after a change of one
     * character.
     */
    private void assertSameAsObjectTab(int ccsid, String text) throws Exception {

        ConverterImplRemote objectTab = new ConverterImplRemote();
        objectTab.setCcsid(ccsid, null);
        int stringType = AS400BidiTransform.getStringType((char)ccsid);
        byte[] bytes = objectTab.stringToByteArray(text, stringType);

        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(ccsid);
        String read = converter.toText(bytes);
        assertEquals(objectTab.byteArrayToString(bytes, 0, bytes.length, stringType), read);
        assertEquals(text, read);
        assertArrayEquals(bytes, converter.toBytes(read));
        assertTrue(converter.isRoundTripExact(read, bytes));

        for (int i = 0; i < read.length(); i++) {
            String changed = read.substring(0, i) + "X" + read.substring(i + 1); //$NON-NLS-1$
            byte[] written = converter.toBytes(changed);
            assertArrayEquals(objectTab.stringToByteArray(changed, stringType), written);
            assertEquals(bytes.length, written.length);
            for (int j = 0; j < bytes.length; j++) {
                if (j != i) {
                    assertEquals("CCSID " + ccsid + ", changed " + i + ", byte " + j, bytes[j], written[j]); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                }
            }
        }
    }

    /**
     * Checks, that the methods for a part of the bytes convert as the methods
     * for all bytes on the part, and that they leave the other bytes as they
     * are.
     */
    private void assertPartSameAsWhole(int ccsid, String text) throws Exception {

        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(ccsid);
        byte[] part = converter.toBytes(text);
        byte[] before = converter.toBytes("XY"); //$NON-NLS-1$
        byte[] after = converter.toBytes("Z"); //$NON-NLS-1$

        byte[] bytes = new byte[before.length + part.length + after.length];
        System.arraycopy(before, 0, bytes, 0, before.length);
        System.arraycopy(part, 0, bytes, before.length, part.length);
        System.arraycopy(after, 0, bytes, before.length + part.length, after.length);

        assertEquals(converter.toText(part), converter.toText(bytes, before.length, part.length));
        assertEquals(text, converter.toText(bytes, before.length, part.length));

        assertArrayEquals(part, converter.toBytes(text, part.length));
    }

    private void assertFieldBytes(int ccsid, String text, int length, String expectedHex) throws Exception {
        assertEquals(ccsid + " '" + text + "'", expectedHex, hex(new CharacterDataAreaConverter(ccsid).toBytes(text, length))); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private void assertFieldBytesAsWholeText(int ccsid, String text, int length) throws Exception {
        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(ccsid);
        byte[] wholeText = converter.toBytes(text + repeat(" ", length - text.length())); //$NON-NLS-1$
        assertEquals(length, wholeText.length);
        assertEquals(ccsid + " '" + text + "'", hex(wholeText), hex(converter.toBytes(text, length))); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private void assertTooLong(int ccsid, String text, int length, int neededBytes) throws Exception {
        try {
            new CharacterDataAreaConverter(ccsid).toBytes(text, length);
            fail("TextDoesNotFitException expected: " + text); //$NON-NLS-1$
        } catch (TextDoesNotFitException e) {
            assertTrue(e.isTooLong());
            assertEquals(neededBytes, e.getNeededBytes());
            assertEquals(length, e.getLength());
            assertEquals(ccsid, e.getCcsid());
            assertEquals("The text needs " + neededBytes + " bytes and does not fit into the " + length + " bytes of the field.", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                e.getMessage());
        }
    }

    private void assertRestNotFillable(int ccsid, String text, int length, int neededBytes) throws Exception {
        try {
            new CharacterDataAreaConverter(ccsid).toBytes(text, length);
            fail("TextDoesNotFitException expected: " + text); //$NON-NLS-1$
        } catch (TextDoesNotFitException e) {
            assertFalse(e.isTooLong());
            assertEquals(neededBytes, e.getNeededBytes());
            assertEquals(length - neededBytes, e.getRemainingBytes());
            assertEquals(ccsid, e.getCcsid());
            assertEquals("The remaining " + (length - neededBytes) + " bytes of the field cannot be filled with blanks of CCSID " + ccsid + ".", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                e.getMessage());
        }
    }

    private static String repeat(String text, int count) {
        StringBuilder buffer = new StringBuilder();
        for (int i = 0; i < count; i++) {
            buffer.append(text);
        }
        return buffer.toString();
    }

    private static String hex(byte[] bytes) {
        StringBuilder buffer = new StringBuilder();
        for (byte b : bytes) {
            buffer.append(String.format("%02X", Integer.valueOf(b & 0xFF))); //$NON-NLS-1$
        }
        return buffer.toString();
    }

    private boolean isRoundTripExact(int ccsid, byte undefinedByte) throws Exception {

        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(ccsid);
        byte[] bytes = new byte[] { (byte)0x40, undefinedByte, (byte)0x40 };

        return converter.isRoundTripExact(converter.toText(bytes), bytes);
    }
}
