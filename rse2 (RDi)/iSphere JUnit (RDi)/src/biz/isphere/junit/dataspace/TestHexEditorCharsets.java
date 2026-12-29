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
    public void testUnknownEncoding() {
        assertNull(HexEditorCharsets.findDescription(charsets, "Cp437")); //$NON-NLS-1$
        assertNull(HexEditorCharsets.findDescription(charsets, null));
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
    public void testFileWithCcsid819() throws Exception {
        DataSpaceFile file = new DataSpaceFile();
        file.setCcsid(819);
        file.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        file.setDataAreaType(DataSpaceFile.DATA_AREA_CHARACTER);
        file.setBytes(new byte[] { 0x41, 0x0A, 0x42 });
        String encoding = new FileDataSpace(file).getCCSIDEncoding();
        assertEquals(charsets.getProperty("ISO8859_1"), HexEditorCharsets.findDescription(charsets, encoding)); //$NON-NLS-1$
    }
}
