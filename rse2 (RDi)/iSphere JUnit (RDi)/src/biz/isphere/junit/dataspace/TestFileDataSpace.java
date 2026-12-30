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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Date;

import org.junit.Test;

import com.ibm.as400.access.CharConverter;

import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.dataspacefileeditor.FileDataSpace;
import biz.isphere.core.internal.RemoteObject;

/**
 * Offline tests of the content of the data space file editor.
 */
public class TestFileDataSpace {

    @Test
    public void testCharacter273() throws Throwable {

        FileDataSpace dataSpace = new FileDataSpace(newCharacter(273, 10));
        assertEquals("*CHAR", dataSpace.getDataType()); //$NON-NLS-1$
        assertEquals(10, dataSpace.getLength());
        assertEquals("10", dataSpace.getLengthAsText()); //$NON-NLS-1$
        assertEquals("Cp273", dataSpace.getCCSIDEncoding()); //$NON-NLS-1$

        assertNull(dataSpace.setValue("Grüße")); //$NON-NLS-1$
        byte[] expected = new byte[10];
        byte[] text = new CharConverter(273).stringToByteArray("Grüße"); //$NON-NLS-1$
        System.arraycopy(text, 0, expected, 0, text.length);
        for (int i = text.length; i < expected.length; i++) {
            expected[i] = 0x40;
        }
        assertArrayEquals(expected, dataSpace.getBytes());
        assertEquals("Grüße     ", dataSpace.getStringValue()); //$NON-NLS-1$

        // too long: refused, bytes unchanged
        Throwable error = dataSpace.setValue("12345678901"); //$NON-NLS-1$
        assertNotNull(error);
        assertArrayEquals(expected, dataSpace.getBytes());
    }

    @Test
    public void testCharacter1141Euro() throws Throwable {
        FileDataSpace dataSpace = new FileDataSpace(newCharacter(1141, 3));
        assertEquals("Cp1141", dataSpace.getCCSIDEncoding()); //$NON-NLS-1$
        assertNull(dataSpace.setValue("€")); //$NON-NLS-1$
        assertArrayEquals(new byte[] { (byte)0x9F, 0x40, 0x40 }, dataSpace.getBytes());
    }

    @Test
    public void testCharacterEncoding37() throws Exception {
        // the list of CCSIDs of the hex editor uses keys like Cp037
        assertEquals("Cp037", new FileDataSpace(newCharacter(37, 1)).getCCSIDEncoding()); //$NON-NLS-1$
    }

    @Test
    public void testCharacterBytesHaveFixedLength() throws Throwable {
        FileDataSpace dataSpace = new FileDataSpace(newCharacter(273, 4));
        dataSpace.setBytes(new byte[] { 1, 2, 3, 4 });
        assertArrayEquals(new byte[] { 1, 2, 3, 4 }, dataSpace.getBytes());
        try {
            dataSpace.setBytes(new byte[] { 1, 2, 3 });
            fail("Length of a character data area is fixed."); //$NON-NLS-1$
        } catch (IllegalArgumentException e) {
            // expected
        }
    }

    @Test
    public void testDecimal() throws Throwable {

        DataSpaceFile file = new DataSpaceFile();
        file.setCcsid(273);
        file.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        file.setDataAreaType(DataSpaceFile.DATA_AREA_DECIMAL);
        file.setLength(5);
        file.setDecimalPositions(2);
        file.setBytes(new byte[] { 0x01, 0x25, 0x0C });

        FileDataSpace dataSpace = new FileDataSpace(file);
        assertEquals("*DEC", dataSpace.getDataType()); //$NON-NLS-1$
        assertEquals("5, 2", dataSpace.getLengthAsText()); //$NON-NLS-1$
        assertEquals("-123.45".length(), dataSpace.getTextLimit()); //$NON-NLS-1$
        assertNull(dataSpace.getCCSIDEncoding());
        assertEquals("12.50", dataSpace.getDecimalValue().toPlainString()); //$NON-NLS-1$

        assertNull(dataSpace.setValue(new BigDecimal("-1.25"))); //$NON-NLS-1$
        assertArrayEquals(new byte[] { 0x00, 0x12, 0x5D }, dataSpace.getBytes());
        assertEquals("-1.25", dataSpace.getDecimalValue().toPlainString()); //$NON-NLS-1$

        assertNotNull(dataSpace.setValue(new BigDecimal("1234.5"))); //$NON-NLS-1$
    }

    @Test
    public void testLogical() throws Throwable {
        DataSpaceFile file = new DataSpaceFile();
        file.setCcsid(273);
        file.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        file.setDataAreaType(DataSpaceFile.DATA_AREA_LOGICAL);
        file.setBytes(new byte[] { DataSpaceFile.LOGICAL_FALSE });

        FileDataSpace dataSpace = new FileDataSpace(file);
        assertEquals(Boolean.FALSE, dataSpace.getBooleanValue());
        dataSpace.setValue(Boolean.TRUE);
        assertArrayEquals(new byte[] { DataSpaceFile.LOGICAL_TRUE }, dataSpace.getBytes());
        assertNull(dataSpace.getCCSIDEncoding());
    }

    @Test
    public void testUserSpace() throws Throwable {
        DataSpaceFile file = new DataSpaceFile();
        file.setCcsid(1141);
        file.setObjectType(DataSpaceFile.TYPE_USER_SPACE);
        file.setBytes(new byte[] { 1, 2, 3 });

        FileDataSpace dataSpace = new FileDataSpace(file);
        // user spaces are treated like character data areas
        assertEquals("*CHAR", dataSpace.getDataType()); //$NON-NLS-1$
        assertEquals("*USRSPC", dataSpace.getObjectType()); //$NON-NLS-1$
        dataSpace.setBytes(new byte[] { 1, 2, 3, 4, 5 });
        assertEquals(5, dataSpace.getLength());
    }

    @Test
    public void testRemoteObject() {
        DataSpaceFile file = newCharacter(273, 1);
        assertNull(new FileDataSpace(file).getRemoteObject());

        file.setObjectLibrary("CLAUDEISPH"); //$NON-NLS-1$
        file.setObjectName("DTA1"); //$NON-NLS-1$
        RemoteObject remoteObject = new FileDataSpace(file).getRemoteObject();
        assertEquals("CLAUDEISPH", remoteObject.getLibrary()); //$NON-NLS-1$
        assertEquals("DTA1", remoteObject.getName()); //$NON-NLS-1$
        assertEquals("*DTAARA", remoteObject.getObjectType()); //$NON-NLS-1$
        assertNull(remoteObject.getConnectionName());
    }

    @Test
    public void testUnchangedBytesAreExportedUnchanged() throws Exception {
        // Review round 3, finding 3.2: the bytes of an unchanged tab are not
        // converted
        byte[] allBytes = new byte[256];
        for (int i = 0; i < allBytes.length; i++) {
            allBytes[i] = (byte)i;
        }
        assertExportedUnchanged(newCharacter(5026, 256), allBytes);
        assertExportedUnchanged(newCharacter(273, 256), allBytes);

        DataSpaceFile decimal = new DataSpaceFile();
        decimal.setCcsid(273);
        decimal.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        decimal.setDataAreaType(DataSpaceFile.DATA_AREA_DECIMAL);
        decimal.setLength(5);
        decimal.setDecimalPositions(2);
        assertExportedUnchanged(decimal, new byte[] { 0x01, 0x25, 0x0C });
    }

    @Test
    public void testCanonicalPath() throws IOException {
        // A19: the same file with another case and with ".." has the same
        // canonical path
        File folder = File.createTempFile("isphere-canonical-", ""); //$NON-NLS-1$ //$NON-NLS-2$
        folder.delete();
        folder.mkdirs();
        File file = new File(folder, "RUSP1234.bin"); //$NON-NLS-1$
        file.createNewFile();
        try {
            File relative = new File(folder, ".." + File.separator + folder.getName() + File.separator + "." + File.separator + "RUSP1234.bin"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            assertEquals(file.getCanonicalPath(), relative.getCanonicalPath());
            if (System.getProperty("os.name").toLowerCase().startsWith("windows")) { //$NON-NLS-1$ //$NON-NLS-2$
                File otherCase = new File(folder.getPath().toUpperCase(), "rusp1234.BIN"); //$NON-NLS-1$
                assertEquals(file.getCanonicalPath(), otherCase.getCanonicalPath());
            }
        } finally {
            file.delete();
            folder.delete();
        }
    }

    private void assertExportedUnchanged(DataSpaceFile content, byte[] bytes) throws IOException {
        content.setBytes(bytes);
        File folder = File.createTempFile("isphere-unchanged-", ""); //$NON-NLS-1$ //$NON-NLS-2$
        folder.delete();
        folder.mkdirs();
        File binFile = new File(folder, "UNCHANGED.bin"); //$NON-NLS-1$
        try {
            FileDataSpace dataSpace = new FileDataSpace(content);
            // the editor takes the bytes of an unchanged tab as they are
            DataSpaceFile.write(binFile, dataSpace.getDataSpaceFile().getBytes(), content.createExportProperties("JUnit", new Date()), null); //$NON-NLS-1$
            assertArrayEquals(bytes, DataSpaceFile.read(binFile).getBytes());
            assertTrue(DataSpaceFile.getPropertiesFile(binFile).exists());
        } finally {
            binFile.delete();
            DataSpaceFile.getPropertiesFile(binFile).delete();
            folder.delete();
        }
    }

    private DataSpaceFile newCharacter(int ccsid, int length) {
        DataSpaceFile file = new DataSpaceFile();
        file.setCcsid(ccsid);
        file.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        file.setDataAreaType(DataSpaceFile.DATA_AREA_CHARACTER);
        byte[] bytes = new byte[length];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = 0x40;
        }
        file.setBytes(bytes);
        return file;
    }
}
