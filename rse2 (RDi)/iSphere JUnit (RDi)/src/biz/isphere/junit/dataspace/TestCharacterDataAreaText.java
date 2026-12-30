/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.dataspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.ibm.as400.access.CharConverter;

import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.dataspaceeditor.CharacterDataAreaText;
import biz.isphere.core.dataspacefileeditor.FileDataSpace;

/**
 * Tests, which character data areas open in the hex editor instead of the text
 * field (plan A23). Offline, no IBM i needed.
 */
public class TestCharacterDataAreaText {

    @Test
    public void testTextWithoutControlCharacters() {
        assertFalse(CharacterDataAreaText.needsHexEditor("HELLO WORLD")); //$NON-NLS-1$
        assertFalse(CharacterDataAreaText.needsHexEditor("")); //$NON-NLS-1$
        assertFalse(CharacterDataAreaText.needsHexEditor(null));
    }

    @Test
    public void testNul() {
        assertTrue(CharacterDataAreaText.needsHexEditor("\u0000HELLO")); //$NON-NLS-1$
        assertTrue(CharacterDataAreaText.needsHexEditor("HEL\u0000LO")); //$NON-NLS-1$
        assertTrue(CharacterDataAreaText.needsHexEditor("HELLO\u0000")); //$NON-NLS-1$
    }

    @Test
    public void testLineBreaks() {
        assertTrue(CharacterDataAreaText.needsHexEditor("LINE1\nLINE2")); //$NON-NLS-1$
        assertTrue(CharacterDataAreaText.needsHexEditor("LINE1\rLINE2")); //$NON-NLS-1$
    }

    @Test
    public void testOtherControlCharactersStayInTextField() {
        // the text field keeps them (plan A23, run A1)
        assertFalse(CharacterDataAreaText.needsHexEditor("A\tB")); //$NON-NLS-1$
        assertFalse(CharacterDataAreaText.needsHexEditor("A\u000bB\u000cC\u001aD\u007fE\u0085F")); //$NON-NLS-1$
    }

    @Test
    public void testFileWithEbcdicControlBytes() {
        // CCSID 273: x'00' NUL, x'25' LF, x'0D' CR, x'05' TAB
        assertTrue(needsHexEditor(273, (byte)0x00));
        assertTrue(needsHexEditor(273, (byte)0x25));
        assertTrue(needsHexEditor(273, (byte)0x0D));
        assertFalse(needsHexEditor(273, (byte)0x05));
        assertFalse(needsHexEditor(273, (byte)0xC1));
    }

    @Test
    public void testFileWithAsciiControlBytes() {
        // CCSID 819: x'0A' LF, x'0D' CR, x'09' TAB
        assertTrue(needsHexEditor(819, (byte)0x0A));
        assertTrue(needsHexEditor(819, (byte)0x0D));
        assertFalse(needsHexEditor(819, (byte)0x09));
    }

    @Test
    public void testOneCharacterPerByteStaysInTextField() {
        assertFalse(CharacterDataAreaText.needsHexEditor("HELLO WORLD", 11)); //$NON-NLS-1$
        assertFalse(CharacterDataAreaText.needsHexEditor("", 0)); //$NON-NLS-1$
        assertFalse(CharacterDataAreaText.needsHexEditor(null, 10));
    }

    @Test
    public void testControlCharactersWithOneCharacterPerByte() {
        assertTrue(CharacterDataAreaText.needsHexEditor("HEL\u0000LO", 6)); //$NON-NLS-1$
        assertTrue(CharacterDataAreaText.needsHexEditor("LINE1\nLINE2", 11)); //$NON-NLS-1$
        assertTrue(CharacterDataAreaText.needsHexEditor("LINE1\rLINE2", 11)); //$NON-NLS-1$
    }

    @Test
    public void testFileWithSingleByteCharacters() throws Exception {
        // CCSID 273: umlauts and sharp s need one byte each
        assertFalse(needsHexEditor(273, "\u00c4\u00d6\u00dc\u00e4\u00f6\u00fc\u00df  ")); //$NON-NLS-1$
    }

    @Test
    public void testFileWithDbcsCharacters() throws Exception {
        // CCSID 5035: SO + 2 DBCS characters + SI + 4 SBCS characters = 10
        // bytes, 6 characters
        assertTrue(needsHexEditor(5035, "\u65e5\u672cABCD")); //$NON-NLS-1$
    }

    @Test
    public void testFileWithUtf8Characters() throws Exception {
        // CCSID 1208: umlauts need two bytes each
        assertTrue(needsHexEditor(1208, "\u00e4\u00f6\u00fc")); //$NON-NLS-1$
    }

    @Test
    public void testFileWithUtf16Characters() throws Exception {
        // CCSID 1200: every character needs two bytes
        assertTrue(needsHexEditor(1200, "ABCD")); //$NON-NLS-1$
    }

    @Test
    public void testLowerCaseKeepsLength() {
        // String.toLowerCase() makes two chars of the dotted capital I
        String text = "\u0130STANBUL ABC"; //$NON-NLS-1$
        String lowerCase = CharacterDataAreaText.toLowerCaseSameLength(text);
        assertEquals(text.length(), lowerCase.length());
        assertEquals("istanbul abc", lowerCase); //$NON-NLS-1$
        assertEquals(9, lowerCase.indexOf("abc")); //$NON-NLS-1$
    }

    @Test
    public void testLowerCaseOfSharpS() {
        assertEquals("stra\u00dfe", CharacterDataAreaText.toLowerCaseSameLength("STRA\u00dfE")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testLowerCaseOfSigma() {
        // final sigma, as String.toLowerCase() and equalsIgnoreCase() find it
        String upperCase = CharacterDataAreaText.toLowerCaseSameLength("\u03a3\u0391\u03a3 \u039a\u0391\u0399"); //$NON-NLS-1$
        String lowerCase = CharacterDataAreaText.toLowerCaseSameLength("\u03c3\u03b1\u03c2"); //$NON-NLS-1$
        assertEquals(0, upperCase.indexOf(lowerCase));
        assertEquals(CharacterDataAreaText.toLowerCaseSameLength("\u03c3\u03b1\u03c2"), //$NON-NLS-1$
            CharacterDataAreaText.toLowerCaseSameLength("\u03a3\u0391\u03a3")); //$NON-NLS-1$
    }

    private boolean needsHexEditor(int ccsid, String text) throws Exception {

        DataSpaceFile file = new DataSpaceFile();
        file.setCcsid(ccsid);
        file.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        file.setDataAreaType(DataSpaceFile.DATA_AREA_CHARACTER);
        file.setBytes(new CharConverter(ccsid).stringToByteArray(text));

        FileDataSpace dataSpace = new FileDataSpace(file);

        return CharacterDataAreaText.needsHexEditor(dataSpace.getStringValue(), dataSpace.getLength());
    }

    private boolean needsHexEditor(int ccsid, byte controlByte) {

        byte[] bytes = new byte[20];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = ccsid == 819 ? (byte)0x20 : (byte)0x40;
        }
        bytes[10] = controlByte;

        DataSpaceFile file = new DataSpaceFile();
        file.setCcsid(ccsid);
        file.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        file.setDataAreaType(DataSpaceFile.DATA_AREA_CHARACTER);
        file.setBytes(bytes);

        return CharacterDataAreaText.needsHexEditor(new FileDataSpace(file).getStringValue());
    }
}
