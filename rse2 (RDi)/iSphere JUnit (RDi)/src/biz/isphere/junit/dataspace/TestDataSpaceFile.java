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

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Properties;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.dataspace.file.DataSpaceFileError;
import biz.isphere.core.dataspace.file.DataSpaceFileWriteException;

/**
 * Offline tests of the file format of data space files (.bin/.properties),
 * shared with iRPGUnit.
 */
public class TestDataSpaceFile {

    private static final String EXPORT_BY = "iSphere JUnit"; //$NON-NLS-1$

    private File folder;

    @Before
    public void setUp() throws IOException {
        folder = File.createTempFile("isphere-dataspace-", ""); //$NON-NLS-1$ //$NON-NLS-2$
        folder.delete();
        folder.mkdirs();
    }

    @After
    public void tearDown() {
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                file.setWritable(true);
                file.delete();
            }
        }
        folder.delete();
    }

    @Test
    public void testRoundTripUserSpace() throws IOException {

        byte[] bytes = allBytes();
        DataSpaceFile dataSpaceFile = createUserSpace(bytes);
        dataSpaceFile.setText("Kundendaten äöüß €"); //$NON-NLS-1$

        File binFile = new File(folder, "RUSP1234.bin"); //$NON-NLS-1$
        DataSpaceFile.write(binFile, bytes, dataSpaceFile.createExportProperties(EXPORT_BY, new Date()), "iSphere export"); //$NON-NLS-1$

        DataSpaceFile readFile = DataSpaceFile.read(binFile);
        assertArrayEquals(bytes, readFile.getBytes());
        assertTrue(readFile.hasPropertiesFile());
        assertEquals(1141, readFile.getCcsid());
        assertEquals("RUSP1234", readFile.getObjectName()); //$NON-NLS-1$
        assertEquals("CLAUDEISPH", readFile.getObjectLibrary()); //$NON-NLS-1$
        assertEquals(DataSpaceFile.TYPE_USER_SPACE, readFile.getObjectType());
        assertEquals("Kundendaten äöüß €", readFile.getText()); //$NON-NLS-1$
        assertEquals(256, readFile.getLength());
        assertEquals(Boolean.TRUE, readFile.getAutoExtend());
        assertEquals(Integer.valueOf(0xFF), readFile.getInitialValue());
        assertTrue(readFile.isTypeKnown());
        assertNull(readFile.checkContent());

        Properties properties = loadProperties(DataSpaceFile.getPropertiesFile(binFile));
        assertEquals("1141", properties.getProperty("ccsid")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("FF", properties.getProperty("userSpace.initialValue")); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(properties.containsKey("library")); //$NON-NLS-1$
        assertNull(properties.getProperty("dataArea.type")); //$NON-NLS-1$
        assertTrue(properties.getProperty("export.date").matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}[+-]\\d{2}:\\d{2}")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals(EXPORT_BY, properties.getProperty("export.by")); //$NON-NLS-1$
        for (Object key : properties.keySet()) {
            String name = (String)key;
            assertTrue("Unexpected key: " + name, name.equals("ccsid") || name.indexOf('.') > 0); //$NON-NLS-1$ //$NON-NLS-2$
        }

        assertFalse(new File(binFile.getPath() + ".tmp").exists()); //$NON-NLS-1$
    }

    @Test
    public void testRoundTripDecimal() throws IOException {

        DataSpaceFile dataSpaceFile = new DataSpaceFile();
        dataSpaceFile.setCcsid(273);
        dataSpaceFile.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        dataSpaceFile.setDataAreaType(DataSpaceFile.DATA_AREA_DECIMAL);
        dataSpaceFile.setLength(5);
        dataSpaceFile.setDecimalPositions(2);
        dataSpaceFile.setBytes(new byte[] { 0x01, 0x25, 0x0D });

        File binFile = new File(folder, "DEC.bin"); //$NON-NLS-1$
        DataSpaceFile.write(binFile, dataSpaceFile.getBytes(), dataSpaceFile.createExportProperties(EXPORT_BY, new Date()), null);

        DataSpaceFile readFile = DataSpaceFile.read(binFile);
        assertTrue(readFile.isTypeKnown());
        assertEquals(5, readFile.getLength());
        assertEquals(2, readFile.getDecimalPositions());
        assertEquals("-12.50", readFile.getDecimalValue().toPlainString()); //$NON-NLS-1$
        assertEquals("-12.50", loadProperties(DataSpaceFile.getPropertiesFile(binFile)).getProperty("dataArea.value")); //$NON-NLS-1$ //$NON-NLS-2$
        assertNull(readFile.checkContent());
    }

    @Test
    public void testCheckContent() {

        assertEquals(DataSpaceFileError.EMPTY, check(DataSpaceFile.TYPE_USER_SPACE, null, 0, 0, new byte[0]).getReason());
        assertNull(DataSpaceFile.checkContent(DataSpaceFile.TYPE_USER_SPACE, null, -1, -1, new byte[16776704]));
        assertEquals(DataSpaceFileError.TOO_LONG, check(DataSpaceFile.TYPE_USER_SPACE, null, -1, -1, new byte[16776705]).getReason());
        assertNull(DataSpaceFile.checkContent(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_CHARACTER, -1, -1, new byte[2000]));
        assertEquals(DataSpaceFileError.TOO_LONG,
            check(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_CHARACTER, -1, -1, new byte[2001]).getReason());

        // Packed decimal: size (5,2) = 3, (24,9) = 13 bytes
        assertEquals(3, DataSpaceFile.getPackedByteLength(5, 2));
        assertEquals(3, DataSpaceFile.getPackedByteLength(4, 0));
        assertEquals(13, DataSpaceFile.getPackedByteLength(24, 9));
        assertNull(DataSpaceFile.checkContent(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_DECIMAL, 5, 2, new byte[] { 0x01, 0x25, 0x0C }));
        assertEquals(DataSpaceFileError.WRONG_LENGTH,
            check(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_DECIMAL, 5, 2, new byte[] { 0x01, 0x25 }).getReason());
        assertEquals(DataSpaceFileError.WRONG_LENGTH,
            check(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_DECIMAL, 5, 2, new byte[] { 0x00, 0x01, 0x25, 0x0C }).getReason());
        assertEquals(DataSpaceFileError.INVALID_PACKED_VALUE,
            check(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_DECIMAL, 5, 2, new byte[] { 0x01, 0x25, 0x01 }).getReason());
        assertEquals(DataSpaceFileError.INVALID_PACKED_VALUE,
            check(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_DECIMAL, 5, 2, new byte[] { 0x0A, 0x25, 0x0F }).getReason());
        assertEquals(DataSpaceFileError.INVALID_DECIMAL_LENGTH,
            check(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_DECIMAL, 25, 2, new byte[13]).getReason());

        assertNull(DataSpaceFile.checkContent(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_LOGICAL, -1, -1, new byte[] { (byte)0xF0 }));
        assertNull(DataSpaceFile.checkContent(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_LOGICAL, -1, -1, new byte[] { (byte)0xF1 }));
        assertEquals(DataSpaceFileError.INVALID_LOGICAL_VALUE,
            check(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_LOGICAL, -1, -1, new byte[] { (byte)'1' }).getReason());
        assertEquals(DataSpaceFileError.WRONG_LENGTH,
            check(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_LOGICAL, -1, -1, new byte[] { (byte)0xF1, (byte)0xF1 }).getReason());

        assertEquals(DataSpaceFileError.TYPE_UNKNOWN, check(null, null, -1, -1, new byte[1]).getReason());
    }

    @Test
    public void testCheckContentPackedDigitBeyondLength() {
        // N7: the packed bytes of an even number of digits have room for one
        // digit more, which must be zero
        assertEquals(DataSpaceFileError.INVALID_PACKED_VALUE,
            check(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_DECIMAL, 4, 2, new byte[] { (byte)0x99, (byte)0x99, (byte)0x9F })
                .getReason());
        assertNull(DataSpaceFile.checkContent(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_DECIMAL, 4, 2,
            new byte[] { 0x09, (byte)0x99, (byte)0x9F }));
        assertEquals("99.99", newDecimal(4, 2, new byte[] { 0x09, (byte)0x99, (byte)0x9F }).getDecimalValue().toPlainString()); //$NON-NLS-1$

        byte[] packed24 = new byte[13];
        packed24[0] = 0x10;
        packed24[12] = 0x0F;
        assertEquals(DataSpaceFileError.INVALID_PACKED_VALUE,
            check(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_DECIMAL, 24, 9, packed24).getReason());

        // an odd number of digits fills the packed bytes
        assertNull(DataSpaceFile.checkContent(DataSpaceFile.TYPE_DATA_AREA, DataSpaceFile.DATA_AREA_DECIMAL, 5, 2,
            new byte[] { (byte)0x99, (byte)0x99, (byte)0x9F }));
        assertEquals("999.99", newDecimal(5, 2, new byte[] { (byte)0x99, (byte)0x99, (byte)0x9F }).getDecimalValue().toPlainString()); //$NON-NLS-1$
    }

    @Test
    public void testCcsid() {
        assertTrue(DataSpaceFile.isValidCcsid(37));
        assertTrue(DataSpaceFile.isValidCcsid(273));
        assertTrue(DataSpaceFile.isValidCcsid(1141));
        assertTrue(DataSpaceFile.isValidCcsid(1208));
        assertFalse(DataSpaceFile.isValidCcsid(0));
        assertFalse(DataSpaceFile.isValidCcsid(65535));
        assertFalse(DataSpaceFile.isValidCcsid(99999));
    }

    @Test
    public void testFileNames() {
        assertEquals("RUSP1234.properties", DataSpaceFile.getPropertiesFile(new File(folder, "RUSP1234.bin")).getName()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("rusp1234.properties", DataSpaceFile.getPropertiesFile(new File(folder, "rusp1234.BIN")).getName()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("RUSP1234", DataSpaceFile.getBaseName(new File(folder, "RUSP1234.bin"))); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("_A_B__C_", DataSpaceFile.toFileName("\"A/B*?C\"")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("ABC_DEF_", DataSpaceFile.toFileName("ABC:DEF|")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testReadFileOfIRPGUnitWriter() throws IOException {

        File binFile = new File(folder, "TESTPGM28.bin"); //$NON-NLS-1$
        writeBytes(binFile, new byte[] { 0, 0, 0, 8, 1, 2, 3, 4 });
        Properties properties = new Properties();
        properties.setProperty("ccsid", "273"); //$NON-NLS-1$ //$NON-NLS-2$
        properties.setProperty("library", "MYLIB"); //$NON-NLS-1$ //$NON-NLS-2$
        properties.setProperty("command", "RUCALLTST"); //$NON-NLS-1$ //$NON-NLS-2$
        properties.setProperty("unknown.key", "x"); //$NON-NLS-1$ //$NON-NLS-2$
        storeProperties(DataSpaceFile.getPropertiesFile(binFile), properties);

        DataSpaceFile readFile = DataSpaceFile.read(binFile);
        assertEquals(273, readFile.getCcsid());
        assertNull(readFile.getObjectType());
        assertNull(readFile.getObjectLibrary());
        assertFalse(readFile.isTypeKnown());

        // write back with the type chosen by the user: all keys are kept
        readFile.setObjectType(DataSpaceFile.TYPE_USER_SPACE);
        DataSpaceFile.write(binFile, readFile.getBytes(), readFile.createWriteBackProperties(EXPORT_BY, new Date()), null);

        Properties writtenBack = loadProperties(DataSpaceFile.getPropertiesFile(binFile));
        assertEquals("MYLIB", writtenBack.getProperty("library")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("RUCALLTST", writtenBack.getProperty("command")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("x", writtenBack.getProperty("unknown.key")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("273", writtenBack.getProperty("ccsid")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("*USRSPC", writtenBack.getProperty("object.type")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("8", writtenBack.getProperty("object.length")); //$NON-NLS-1$ //$NON-NLS-2$

        DataSpaceFile reread = DataSpaceFile.read(binFile);
        assertTrue(reread.isTypeKnown());
    }

    @Test
    public void testWriteBackCreatesMissingPropertiesFile() throws IOException {

        File binFile = new File(folder, "NOPROPS.bin"); //$NON-NLS-1$
        writeBytes(binFile, new byte[] { 1, 2, 3 });

        DataSpaceFile readFile = DataSpaceFile.read(binFile);
        assertFalse(readFile.hasPropertiesFile());
        assertEquals(-1, readFile.getCcsid());

        readFile.setObjectType(DataSpaceFile.TYPE_USER_SPACE);
        readFile.setCcsid(37);
        DataSpaceFile.write(binFile, readFile.getBytes(), readFile.createWriteBackProperties(EXPORT_BY, new Date()), null);

        assertTrue(DataSpaceFile.getPropertiesFile(binFile).exists());
        assertEquals("37", loadProperties(DataSpaceFile.getPropertiesFile(binFile)).getProperty("ccsid")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testReadOnlyFileIsNotReplaced() throws IOException {

        File binFile = new File(folder, "RO.bin"); //$NON-NLS-1$
        writeBytes(binFile, new byte[] { 1, 2, 3 });
        binFile.setReadOnly();
        // a user, that may write any file (e.g. on the IBM i), ignores the
        // read-only flag
        Assume.assumeFalse(binFile.canWrite());

        DataSpaceFile dataSpaceFile = createUserSpace(new byte[] { 9, 9, 9 });
        try {
            DataSpaceFile.write(binFile, dataSpaceFile.getBytes(), dataSpaceFile.createExportProperties(EXPORT_BY, new Date()), null);
            fail("Read-only file must not be replaced."); //$NON-NLS-1$
        } catch (DataSpaceFileWriteException e) {
            assertEquals(DataSpaceFileWriteException.READ_ONLY, e.getReason());
        }

        assertArrayEquals(new byte[] { 1, 2, 3 }, readBytes(binFile));
        assertFalse(new File(binFile.getPath() + ".tmp").exists()); //$NON-NLS-1$
        assertFalse(DataSpaceFile.getPropertiesFile(binFile).exists());
    }

    @Test
    public void testFileHeldOpenIsNotReplaced() throws IOException {

        File binFile = new File(folder, "OPEN.bin"); //$NON-NLS-1$
        writeBytes(binFile, new byte[] { 1, 2, 3 });

        DataSpaceFile dataSpaceFile = createUserSpace(new byte[] { 9, 9, 9 });
        InputStream in = new FileInputStream(binFile);
        try {
            DataSpaceFile.write(binFile, dataSpaceFile.getBytes(), dataSpaceFile.createExportProperties(EXPORT_BY, new Date()), null);
            if (System.getProperty("os.name").toLowerCase().startsWith("windows")) { //$NON-NLS-1$ //$NON-NLS-2$
                fail("A file, that is held open, cannot be replaced on Windows."); //$NON-NLS-1$
            }
        } catch (DataSpaceFileWriteException e) {
            assertEquals(DataSpaceFileWriteException.NOT_REPLACED, e.getReason());
            assertTrue(e.getTmpFile().exists());
            assertArrayEquals(new byte[] { 9, 9, 9 }, readBytes(e.getTmpFile()));
        } finally {
            in.close();
        }

        if (System.getProperty("os.name").toLowerCase().startsWith("windows")) { //$NON-NLS-1$ //$NON-NLS-2$
            assertArrayEquals(new byte[] { 1, 2, 3 }, readBytes(binFile));
            assertFalse(new File(DataSpaceFile.getPropertiesFile(binFile).getPath() + ".tmp").exists()); //$NON-NLS-1$
        }
    }

    @Test
    public void testFormatDate() throws Exception {
        // ISO 8601 with a colon in the time zone, in the default time zone of
        // the test
        Date date = new Date(1234567890000L);
        String formatted = DataSpaceFile.formatDate(date);
        assertTrue(formatted, formatted.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}[+-]\\d{2}:\\d{2}")); //$NON-NLS-1$
        String withoutColon = formatted.substring(0, formatted.length() - 3) + formatted.substring(formatted.length() - 2);
        assertEquals(date, new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ").parse(withoutColon)); //$NON-NLS-1$
    }

    private DataSpaceFileError check(String objectType, String dataAreaType, int length, int decimalPositions, byte[] bytes) {
        DataSpaceFileError error = DataSpaceFile.checkContent(objectType, dataAreaType, length, decimalPositions, bytes);
        if (error == null) {
            fail("Error expected."); //$NON-NLS-1$
        }
        return error;
    }

    private DataSpaceFile newDecimal(int length, int decimalPositions, byte[] bytes) {
        DataSpaceFile dataSpaceFile = new DataSpaceFile();
        dataSpaceFile.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        dataSpaceFile.setDataAreaType(DataSpaceFile.DATA_AREA_DECIMAL);
        dataSpaceFile.setLength(length);
        dataSpaceFile.setDecimalPositions(decimalPositions);
        dataSpaceFile.setBytes(bytes);
        return dataSpaceFile;
    }

    private DataSpaceFile createUserSpace(byte[] bytes) {
        DataSpaceFile dataSpaceFile = new DataSpaceFile();
        dataSpaceFile.setCcsid(1141);
        dataSpaceFile.setObjectName("RUSP1234"); //$NON-NLS-1$
        dataSpaceFile.setObjectLibrary("CLAUDEISPH"); //$NON-NLS-1$
        dataSpaceFile.setObjectType(DataSpaceFile.TYPE_USER_SPACE);
        dataSpaceFile.setAutoExtend(Boolean.TRUE);
        dataSpaceFile.setInitialValue(Integer.valueOf(0xFF));
        dataSpaceFile.setBytes(bytes);
        return dataSpaceFile;
    }

    private byte[] allBytes() {
        byte[] bytes = new byte[256];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte)i;
        }
        return bytes;
    }

    private Properties loadProperties(File file) throws IOException {
        InputStream in = new FileInputStream(file);
        try {
            Properties properties = new Properties();
            properties.load(in);
            return properties;
        } finally {
            in.close();
        }
    }

    private void storeProperties(File file, Properties properties) throws IOException {
        OutputStream out = new FileOutputStream(file);
        try {
            properties.store(out, null);
        } finally {
            out.close();
        }
    }

    private void writeBytes(File file, byte[] bytes) throws IOException {
        OutputStream out = new FileOutputStream(file);
        try {
            out.write(bytes);
        } finally {
            out.close();
        }
    }

    private byte[] readBytes(File file) throws IOException {
        InputStream in = new FileInputStream(file);
        try {
            byte[] bytes = new byte[(int)file.length()];
            int offset = 0;
            while (offset < bytes.length) {
                int count = in.read(bytes, offset, bytes.length - offset);
                if (count < 0) {
                    break;
                }
                offset += count;
            }
            return bytes;
        } finally {
            in.close();
        }
    }
}
