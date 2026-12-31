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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.util.Properties;

import org.junit.Before;
import org.junit.Test;

import com.ibm.as400.access.CharConverter;

import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.dataspaceeditor.delegates.HexEditorCharsets;
import biz.isphere.core.dataspacefileeditor.FileDataSpace;

/**
 * Tests, which entry of the list of character sets the hex editor selects for
 * the encoding of a data space (review A23, finding 1.1). Offline, with the
 * real list of the hex editor.
 */
public class TestHexEditorCharsets {

    private Properties charsets;

    @Before
    public void setUp() throws Exception {
        charsets = new Properties();
        InputStream in = getClass().getResourceAsStream("/biz/isphere/core/swt/widgets/hexeditor/internal/ccsid.properties"); //$NON-NLS-1$
        assertNotNull(in);
        try {
            charsets.load(in);
        } finally {
            in.close();
        }
    }

    @Test
    public void testEbcdicByKey() {
        assertTrue(HexEditorCharsets.findDescription(charsets, "Cp273").startsWith("273:")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(HexEditorCharsets.findDescription(charsets, "Cp1141").startsWith("1141:")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(HexEditorCharsets.findDescription(charsets, "Cp037").startsWith("037:")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testAsciiByName() {
        assertEquals(charsets.getProperty("ISO8859_1"), HexEditorCharsets.findDescription(charsets, "ISO8859_1")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(HexEditorCharsets.findDescription(charsets, "Cp1252").startsWith("1252:")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testJavaNames() {
        // canonical Java names, that jt400 of RDi 9.9 (JTOpen 21.0.7) returns
        // instead of the keys of the list
        assertFindsEntry("IBM273", "Cp273"); //$NON-NLS-1$ //$NON-NLS-2$
        assertFindsEntry("IBM01141", "Cp1141"); //$NON-NLS-1$ //$NON-NLS-2$
        assertFindsEntry("IBM037", "Cp037"); //$NON-NLS-1$ //$NON-NLS-2$
        assertFindsEntry("x-IBM875", "Cp875"); //$NON-NLS-1$ //$NON-NLS-2$
        assertFindsEntry("ISO-8859-1", "ISO8859_1"); //$NON-NLS-1$ //$NON-NLS-2$
        assertFindsEntry("windows-1252", "Cp1252"); //$NON-NLS-1$ //$NON-NLS-2$
        assertFindsEntry("US-ASCII", "ASCII"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testUnknownEncoding() {
        assertNull(HexEditorCharsets.findDescription(charsets, "Cp437")); //$NON-NLS-1$
        // known to the Java runtime, but not in the list
        assertNull(HexEditorCharsets.findDescription(charsets, "IBM437")); //$NON-NLS-1$
        // illegal name and name unknown to the Java runtime, no exception
        assertNull(HexEditorCharsets.findDescription(charsets, "bad name!")); //$NON-NLS-1$
        assertNull(HexEditorCharsets.findDescription(charsets, "1155")); //$NON-NLS-1$
        assertNull(HexEditorCharsets.findDescription(charsets, null));
    }

    @Test
    public void testUnknownKeysAreSkipped() {
        // a key, that the Java runtime does not know, causes no exception
        Properties unknownKeys = new Properties();
        unknownKeys.setProperty("bad name!", "illegal name"); //$NON-NLS-1$ //$NON-NLS-2$
        unknownKeys.setProperty("1155", "unknown name"); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull(HexEditorCharsets.findDescription(unknownKeys, "IBM273")); //$NON-NLS-1$
    }

    @Test
    public void testSupportedEncodings() throws Exception {
        // added to the list of the hex editor only, when the Java runtime knows
        // them
        assertTrue(HexEditorCharsets.isSupported("Cp437")); //$NON-NLS-1$
        assertTrue(HexEditorCharsets.isSupported("UTF-8")); //$NON-NLS-1$
        assertFalse(HexEditorCharsets.isSupported(null));
        assertFalse(HexEditorCharsets.isSupported("bad name!")); //$NON-NLS-1$
        // jt400 returns only the number for CCSID 1155 (review A23, finding
        // 2.1)
        String encoding = new CharConverter(1155).getEncoding();
        assertFalse(encoding, HexEditorCharsets.isSupported(encoding));
    }

    @Test
    public void testFileEncodingFindsEntry() throws Exception {
        // with the encoding, that the jt400 of the class path returns for the
        // CCSID: Cp273 (RDi 9.6/9.8) or IBM273 (RDi 9.9, JTOpen 21.0.7)
        assertFileFindsEntry(819, "ISO8859_1"); //$NON-NLS-1$
        assertFileFindsEntry(37, "Cp037"); //$NON-NLS-1$
        assertFileFindsEntry(273, "Cp273"); //$NON-NLS-1$
        assertFileFindsEntry(1141, "Cp1141"); //$NON-NLS-1$
        assertFileFindsEntry(1252, "Cp1252"); //$NON-NLS-1$
        assertFileFindsEntry(367, "ASCII"); //$NON-NLS-1$
        // jt400 of RDi 9.6/9.8 returns Cp923, no key of the list, but an alias
        // of ISO-8859-15 (plan review 1, finding 1.1)
        assertFileFindsEntry(923, "ISO8859_15"); //$NON-NLS-1$
    }

    private void assertFindsEntry(String encoding, String key) {
        String expected = charsets.getProperty(key);
        assertNotNull(key, expected);
        assertEquals(encoding, expected, HexEditorCharsets.findDescription(charsets, encoding));
    }

    private void assertFileFindsEntry(int ccsid, String key) throws Exception {
        DataSpaceFile file = new DataSpaceFile();
        file.setCcsid(ccsid);
        file.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        file.setDataAreaType(DataSpaceFile.DATA_AREA_CHARACTER);
        file.setBytes(new byte[] { 0x41, 0x0A, 0x42 });
        assertFindsEntry(new FileDataSpace(file).getCCSIDEncoding(), key);
    }
}
