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
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import com.ibm.as400.access.AS400BidiTransform;
import com.ibm.as400.access.ConverterImplRemote;

import biz.isphere.core.dataspaceeditor.CharacterDataAreaConverter;

/**
 * Tests the converter of the text of character data areas: bidi CCSIDs as in
 * the editor of the object of the IBM i, characters and bytes, that the CCSID
 * does not know. Offline, no IBM i needed.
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

        try {
            converter.toBytes("ABCD", new byte[6], 4, 4); //$NON-NLS-1$
            fail("ArrayIndexOutOfBoundsException expected."); //$NON-NLS-1$
        } catch (ArrayIndexOutOfBoundsException e) {
            // expected
        }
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

        byte[] written = new byte[bytes.length];
        System.arraycopy(before, 0, written, 0, before.length);
        System.arraycopy(after, 0, written, before.length + part.length, after.length);
        converter.toBytes(text, written, before.length, part.length);
        assertArrayEquals(bytes, written);
    }

    private boolean isRoundTripExact(int ccsid, byte undefinedByte) throws Exception {

        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(ccsid);
        byte[] bytes = new byte[] { (byte)0x40, undefinedByte, (byte)0x40 };

        return converter.isRoundTripExact(converter.toText(bytes), bytes);
    }
}
