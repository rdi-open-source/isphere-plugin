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
import java.nio.charset.Charset;
import java.util.Date;

import org.junit.Test;

import com.ibm.as400.access.AS400BidiTransform;
import com.ibm.as400.access.CharConverter;
import com.ibm.as400.access.ConverterImplRemote;

import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.dataspaceeditordesigner.model.DDataSpaceValue;
import biz.isphere.core.dataspacefileeditor.FileDataSpace;
import biz.isphere.core.internal.RemoteObject;
import biz.isphere.core.internal.exception.InvalidDecimalBytesException;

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
        assertCharset("Cp273", dataSpace.getCCSIDEncoding()); //$NON-NLS-1$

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
        assertCharset("Cp1141", dataSpace.getCCSIDEncoding()); //$NON-NLS-1$
        assertNull(dataSpace.setValue("€")); //$NON-NLS-1$
        assertArrayEquals(new byte[] { (byte)0x9F, 0x40, 0x40 }, dataSpace.getBytes());
    }

    @Test
    public void testCharacterBidi() throws Throwable {
        // shalom olam 123 abc
        assertBidiRoundTrip(424, "\u05e9\u05dc\u05d5\u05dd \u05e2\u05d5\u05dc\u05dd 123 abc"); //$NON-NLS-1$
        // marhaban bialealam
        assertBidiRoundTrip(420, "\u0645\u0631\u062d\u0628\u0627 \u0628\u0627\u0644\u0639\u0627\u0644\u0645"); //$NON-NLS-1$
    }

    @Test
    public void testCharacterConverter() throws Exception {
        assertEquals(273, new FileDataSpace(newCharacter(273, 1)).getCharacterDataAreaConverter().getCcsid());
        assertNull(new FileDataSpace(newLogical(DataSpaceFile.LOGICAL_TRUE)).getCharacterDataAreaConverter());
        assertNull(new FileDataSpace(newDecimal(5, 2, new byte[] { 0x01, 0x25, 0x0C })).getCharacterDataAreaConverter());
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
        // the file stores the value packed, the designer gets it zoned
        assertArrayEquals(new byte[] { 0x00, 0x12, 0x5D }, file.getBytes());
        assertArrayEquals(new byte[] { (byte)0xF0, (byte)0xF0, (byte)0xF1, (byte)0xF2, (byte)0xD5 }, dataSpace.getBytes());
        assertEquals("-1.25", dataSpace.getDecimalValue().toPlainString()); //$NON-NLS-1$

        assertNotNull(dataSpace.setValue(new BigDecimal("1234.5"))); //$NON-NLS-1$
    }

    @Test
    public void testLogical() throws Throwable {
        DataSpaceFile file = newLogical(DataSpaceFile.LOGICAL_FALSE);

        FileDataSpace dataSpace = new FileDataSpace(file);
        assertEquals(Boolean.FALSE, dataSpace.getBooleanValue());
        dataSpace.setValue(Boolean.TRUE);
        // the file stores x'F1', the designer gets '1'
        assertArrayEquals(new byte[] { DataSpaceFile.LOGICAL_TRUE }, file.getBytes());
        assertArrayEquals("1".getBytes(), dataSpace.getBytes()); //$NON-NLS-1$
        assertNull(dataSpace.getCCSIDEncoding());
    }

    @Test
    public void testSetBytesOfDesigner() throws Throwable {
        // M4: the designer sets the bytes, that it got from getBytes()
        DataSpaceFile logical = newLogical(DataSpaceFile.LOGICAL_FALSE);
        new FileDataSpace(logical).setBytes("1".getBytes()); //$NON-NLS-1$
        assertArrayEquals(new byte[] { DataSpaceFile.LOGICAL_TRUE }, logical.getBytes());
        assertNull(logical.checkContent());
        new FileDataSpace(logical).setBytes("0".getBytes()); //$NON-NLS-1$
        assertArrayEquals(new byte[] { DataSpaceFile.LOGICAL_FALSE }, logical.getBytes());
        assertNull(logical.checkContent());

        DataSpaceFile decimal = newDecimal(5, 2, new byte[] { 0x01, 0x25, 0x0C });
        new FileDataSpace(decimal).setBytes(new byte[] { (byte)0xF0, (byte)0xF0, (byte)0xF1, (byte)0xF2, (byte)0xD5 });
        assertArrayEquals(new byte[] { 0x00, 0x12, 0x5D }, decimal.getBytes());
        assertNull(decimal.checkContent());
    }

    @Test
    public void testDecimalNeedingAllDigitsOfDesigner() throws Throwable {
        // A negative value, that needs all digits: the sign is the zone of the
        // last digit
        byte[] bytes = new byte[] { 0x12, 0x34, 0x5D };
        DataSpaceFile decimal = newDecimal(5, 2, bytes.clone());
        assertNull(decimal.checkContent());
        assertEquals("-123.45", decimal.getDecimalValue().toPlainString()); //$NON-NLS-1$
        FileDataSpace dataSpace = new FileDataSpace(decimal);
        byte[] zoned = dataSpace.getBytes();
        assertArrayEquals(new byte[] { (byte)0xF1, (byte)0xF2, (byte)0xF3, (byte)0xF4, (byte)0xD5 }, zoned);

        dataSpace.setBytes(zoned);
        assertArrayEquals(bytes, decimal.getBytes());
        assertNull(decimal.checkContent());
    }

    @Test
    public void testInvalidBytesOfDesigner() throws Throwable {
        // A layout with a text field over a decimal data area wrote bytes, that
        // are not a zoned decimal value: nothing is saved, the message names
        // the bytes.
        byte[] bytes = new byte[] { 0x01, 0x25, 0x0C };
        DataSpaceFile decimal = newDecimal(5, 2, bytes.clone());
        try {
            new FileDataSpace(decimal).setBytes(new byte[] { (byte)0xF0, (byte)0xF0, (byte)0xF1, (byte)0xF5, (byte)0x90 });
            fail("InvalidDecimalBytesException expected."); //$NON-NLS-1$
        } catch (InvalidDecimalBytesException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("F0F0F1F590")); //$NON-NLS-1$
            assertTrue(e.getCause() instanceof NumberFormatException);
        }
        assertArrayEquals(bytes, decimal.getBytes());
        assertNull(decimal.checkContent());
    }

    @Test
    public void testDesignerEditor() throws Throwable {
        // M4: path of DataSpaceEditorDelegate: getBytes() -> DDataSpaceValue ->
        // set...() -> setBytes()
        RemoteObject remoteObject = new RemoteObject((String)null, "DTA1", "CLAUDEISPH", "*DTAARA", ""); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        DataSpaceFile logical = newLogical(DataSpaceFile.LOGICAL_TRUE);
        FileDataSpace logicalDataSpace = new FileDataSpace(logical);
        DDataSpaceValue logicalValue = DDataSpaceValue.getCharacterInstance(remoteObject, logicalDataSpace.getCharacterDataAreaConverter(),
            logicalDataSpace.getBytes());
        assertEquals(Boolean.TRUE, logicalValue.getBoolean(0, 1));
        logicalValue.setBoolean(Boolean.TRUE, 0, 1);
        logicalDataSpace.setBytes(logicalValue.getBytes());
        assertArrayEquals(new byte[] { DataSpaceFile.LOGICAL_TRUE }, logical.getBytes());
        assertNull(logical.checkContent());

        DataSpaceFile decimal = newDecimal(5, 2, new byte[] { 0x12, 0x34, 0x5F });
        FileDataSpace decimalDataSpace = new FileDataSpace(decimal);
        DDataSpaceValue decimalValue = DDataSpaceValue.getCharacterInstance(remoteObject, decimalDataSpace.getCharacterDataAreaConverter(),
            decimalDataSpace.getBytes());
        assertEquals("123.45", decimalValue.getDecimal(0, 5, 2).toPlainString()); //$NON-NLS-1$
        decimalValue.setDecimal(new BigDecimal("-1.25"), 0, 5, 2); //$NON-NLS-1$
        decimalDataSpace.setBytes(decimalValue.getBytes());
        assertArrayEquals(new byte[] { 0x00, 0x12, 0x5D }, decimal.getBytes());
        assertNull(decimal.checkContent());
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

    /**
     * The encoding names the character set of the CCSID, whatever name jt400
     * uses: <code>Cp273</code> (RDi 9.6/9.8) or <code>IBM273</code> (RDi 9.9,
     * JTOpen 21.0.7).
     */
    private void assertCharset(String expected, String encoding) {
        assertEquals(encoding, Charset.forName(expected), Charset.forName(encoding));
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

    /**
     * The file tab shows a bidi text as the editor of the object of the IBM i
     * (jt400 DataAreaImplRemote with the string type of the CCSID) and saves it
     * byte by byte, unchanged and after a change of the last character.
     */
    private void assertBidiRoundTrip(int ccsid, String text) throws Throwable {

        ConverterImplRemote objectTab = new ConverterImplRemote();
        objectTab.setCcsid(ccsid, null);
        int stringType = AS400BidiTransform.getStringType((char)ccsid);
        byte[] bytes = objectTab.stringToByteArray(text, stringType);

        DataSpaceFile file = newCharacter(ccsid, bytes.length);
        file.setBytes(bytes.clone());
        FileDataSpace dataSpace = new FileDataSpace(file);
        assertEquals(text, dataSpace.getStringValue());

        assertNull(dataSpace.setValue(dataSpace.getStringValue()));
        assertArrayEquals(bytes, dataSpace.getBytes());

        String changed = text.substring(0, text.length() - 1) + "X"; //$NON-NLS-1$
        assertNull(dataSpace.setValue(changed));
        byte[] expected = objectTab.stringToByteArray(changed, stringType);
        assertArrayEquals(expected, dataSpace.getBytes());
        for (int i = 0; i < bytes.length - 1; i++) {
            assertEquals(bytes[i], expected[i]);
        }
    }

    private DataSpaceFile newLogical(byte value) {
        DataSpaceFile file = new DataSpaceFile();
        file.setCcsid(273);
        file.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        file.setDataAreaType(DataSpaceFile.DATA_AREA_LOGICAL);
        file.setBytes(new byte[] { value });
        return file;
    }

    private DataSpaceFile newDecimal(int length, int decimalPositions, byte[] bytes) {
        DataSpaceFile file = new DataSpaceFile();
        file.setCcsid(273);
        file.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        file.setDataAreaType(DataSpaceFile.DATA_AREA_DECIMAL);
        file.setLength(length);
        file.setDecimalPositions(decimalPositions);
        file.setBytes(bytes);
        return file;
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
