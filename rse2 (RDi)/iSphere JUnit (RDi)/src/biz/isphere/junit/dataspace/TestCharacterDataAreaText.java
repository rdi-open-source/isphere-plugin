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

import org.junit.Test;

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
