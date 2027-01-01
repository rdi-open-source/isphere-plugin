/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.file;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Properties;

import com.ibm.as400.access.AS400PackedDecimal;
import com.ibm.as400.access.CharConverter;

/**
 * A data space object (user space or data area) stored in a pair of PC files:
 * <code>&lt;NAME&gt;.bin</code> holds the raw bytes of the object,
 * <code>&lt;NAME&gt;.properties</code> holds the CCSID of the text fields and
 * informational keys of iSphere.
 * <p>
 * The format is shared with iRPGUnit: the key <code>ccsid</code> is required by
 * the readers, the key <code>library</code> belongs to iRPGUnit and is never
 * written by iSphere. The keys of iSphere are qualified with a dot.
 * <p>
 * This class depends on Java and the jt400 converters only, so that it can be
 * tested without a running Eclipse and without a connection to an IBM i.
 */
public class DataSpaceFile {

    public static final String EXTENSION_BIN = ".bin"; //$NON-NLS-1$
    public static final String EXTENSION_PROPERTIES = ".properties"; //$NON-NLS-1$
    public static final String EXTENSION_TMP = ".tmp"; //$NON-NLS-1$

    public static final String KEY_CCSID = "ccsid"; //$NON-NLS-1$
    public static final String KEY_OBJECT_NAME = "object.name"; //$NON-NLS-1$
    public static final String KEY_OBJECT_LIBRARY = "object.library"; //$NON-NLS-1$
    public static final String KEY_OBJECT_TYPE = "object.type"; //$NON-NLS-1$
    public static final String KEY_OBJECT_TEXT = "object.text"; //$NON-NLS-1$
    public static final String KEY_OBJECT_LENGTH = "object.length"; //$NON-NLS-1$
    public static final String KEY_OBJECT_EXTENDED_ATTRIBUTE = "object.extendedAttribute"; //$NON-NLS-1$
    public static final String KEY_USER_SPACE_AUTO_EXTEND = "userSpace.autoExtend"; //$NON-NLS-1$
    public static final String KEY_USER_SPACE_INITIAL_VALUE = "userSpace.initialValue"; //$NON-NLS-1$
    public static final String KEY_DATA_AREA_TYPE = "dataArea.type"; //$NON-NLS-1$
    public static final String KEY_DATA_AREA_DECIMAL_POSITIONS = "dataArea.decimalPositions"; //$NON-NLS-1$
    public static final String KEY_DATA_AREA_VALUE = "dataArea.value"; //$NON-NLS-1$
    public static final String KEY_EXPORT_DATE = "export.date"; //$NON-NLS-1$
    public static final String KEY_EXPORT_BY = "export.by"; //$NON-NLS-1$

    public static final String TYPE_USER_SPACE = "*USRSPC"; //$NON-NLS-1$
    public static final String TYPE_DATA_AREA = "*DTAARA"; //$NON-NLS-1$
    public static final String DATA_AREA_CHARACTER = "*CHAR"; //$NON-NLS-1$
    public static final String DATA_AREA_DECIMAL = "*DEC"; //$NON-NLS-1$
    public static final String DATA_AREA_LOGICAL = "*LGL"; //$NON-NLS-1$

    public static final int MAX_USER_SPACE_LENGTH = 16776704;
    public static final int MAX_CHARACTER_LENGTH = 2000;
    public static final int MAX_DECIMAL_DIGITS = 24;
    public static final int MAX_DECIMAL_POSITIONS = 9;
    public static final int MIN_CCSID = 1;
    public static final int MAX_CCSID = 65533;

    public static final byte LOGICAL_TRUE = (byte)0xF1;
    public static final byte LOGICAL_FALSE = (byte)0xF0;

    private static final int UNKNOWN = -1;
    private static final String WINDOWS_FORBIDDEN_CHARACTERS = "\"/\\:*?<>|"; //$NON-NLS-1$

    private byte[] bytes;
    private Properties properties;
    private boolean hasPropertiesFile;

    private int ccsid;
    private String objectName;
    private String objectLibrary;
    private String objectType;
    private String text;
    private int length;
    private String extendedAttribute;
    private Boolean autoExtend;
    private Integer initialValue;
    private String dataAreaType;
    private int decimalPositions;

    /**
     * Produces a new, empty data space file.
     */
    public DataSpaceFile() {
        this.bytes = new byte[0];
        this.properties = new Properties();
        this.hasPropertiesFile = false;
        this.ccsid = UNKNOWN;
        this.length = UNKNOWN;
        this.decimalPositions = UNKNOWN;
    }

    /**
     * Reads a data space file. The properties file is optional. Keys with
     * invalid values are treated as missing.
     *
     * @param binFile - the <code>.bin</code> file
     * @return the data space file
     * @throws IOException
     */
    public static DataSpaceFile read(File binFile) throws IOException {

        DataSpaceFile dataSpaceFile = new DataSpaceFile();
        dataSpaceFile.bytes = readBytes(binFile);

        File propertiesFile = getPropertiesFile(binFile);
        if (propertiesFile.exists()) {
            dataSpaceFile.properties = readProperties(propertiesFile);
            dataSpaceFile.hasPropertiesFile = true;
            dataSpaceFile.loadFromProperties();
        }

        return dataSpaceFile;
    }

    private void loadFromProperties() {

        ccsid = parseInt(properties.getProperty(KEY_CCSID), UNKNOWN);
        objectName = trimToNull(properties.getProperty(KEY_OBJECT_NAME));
        objectLibrary = trimToNull(properties.getProperty(KEY_OBJECT_LIBRARY));
        objectType = parseObjectType(properties.getProperty(KEY_OBJECT_TYPE));
        text = properties.getProperty(KEY_OBJECT_TEXT);
        length = parseInt(properties.getProperty(KEY_OBJECT_LENGTH), UNKNOWN);
        extendedAttribute = trimToNull(properties.getProperty(KEY_OBJECT_EXTENDED_ATTRIBUTE));
        autoExtend = parseBoolean(properties.getProperty(KEY_USER_SPACE_AUTO_EXTEND));
        initialValue = parseHexByte(properties.getProperty(KEY_USER_SPACE_INITIAL_VALUE));
        dataAreaType = parseDataAreaType(properties.getProperty(KEY_DATA_AREA_TYPE));
        decimalPositions = parseInt(properties.getProperty(KEY_DATA_AREA_DECIMAL_POSITIONS), UNKNOWN);

        if (!TYPE_DATA_AREA.equals(objectType)) {
            dataAreaType = null;
        }
    }

    /**
     * Returns whether the type of the content is known completely, so that the
     * content can be opened without asking the user for its type.
     *
     * @return <code>true</code>, when the type is known
     */
    public boolean isTypeKnown() {

        if (TYPE_USER_SPACE.equals(objectType)) {
            return true;
        }

        if (!TYPE_DATA_AREA.equals(objectType)) {
            return false;
        }

        if (DATA_AREA_CHARACTER.equals(dataAreaType) || DATA_AREA_LOGICAL.equals(dataAreaType)) {
            return true;
        }

        if (DATA_AREA_DECIMAL.equals(dataAreaType)) {
            return length > 0 && decimalPositions >= 0;
        }

        return false;
    }

    /**
     * Checks the size and the content of the bytes against the type.
     *
     * @return <code>null</code>, if the content is valid, otherwise the error
     */
    public DataSpaceFileError checkContent() {
        return checkContent(objectType, dataAreaType, length, decimalPositions, bytes);
    }

    /**
     * Checks the size and the content of bytes against a type.
     *
     * @param anObjectType - <code>*USRSPC</code> or <code>*DTAARA</code>
     * @param aDataAreaType - <code>*CHAR</code>, <code>*DEC</code> or
     *        <code>*LGL</code>, only used for data areas
     * @param aLength - number of digits of a decimal data area
     * @param aDecimalPositions - decimal positions of a decimal data area
     * @param someBytes - the bytes to check
     * @return <code>null</code>, if the content is valid, otherwise the error
     */
    public static DataSpaceFileError checkContent(String anObjectType, String aDataAreaType, int aLength, int aDecimalPositions, byte[] someBytes) {

        if (someBytes == null || someBytes.length == 0) {
            return new DataSpaceFileError(DataSpaceFileError.EMPTY);
        }

        if (TYPE_USER_SPACE.equals(anObjectType)) {
            if (someBytes.length > MAX_USER_SPACE_LENGTH) {
                return new DataSpaceFileError(DataSpaceFileError.TOO_LONG, someBytes.length, MAX_USER_SPACE_LENGTH);
            }
            return null;
        }

        if (!TYPE_DATA_AREA.equals(anObjectType)) {
            return new DataSpaceFileError(DataSpaceFileError.TYPE_UNKNOWN);
        }

        if (DATA_AREA_CHARACTER.equals(aDataAreaType)) {
            if (someBytes.length > MAX_CHARACTER_LENGTH) {
                return new DataSpaceFileError(DataSpaceFileError.TOO_LONG, someBytes.length, MAX_CHARACTER_LENGTH);
            }
            return null;
        }

        if (DATA_AREA_DECIMAL.equals(aDataAreaType)) {
            if (aLength < 1 || aLength > MAX_DECIMAL_DIGITS || aDecimalPositions < 0 || aDecimalPositions > MAX_DECIMAL_POSITIONS
                || aDecimalPositions > aLength) {
                return new DataSpaceFileError(DataSpaceFileError.INVALID_DECIMAL_LENGTH, aLength, aDecimalPositions);
            }
            int expectedLength = getPackedByteLength(aLength, aDecimalPositions);
            if (someBytes.length != expectedLength) {
                return new DataSpaceFileError(DataSpaceFileError.WRONG_LENGTH, someBytes.length, expectedLength);
            }
            BigDecimal value;
            try {
                value = (BigDecimal)new AS400PackedDecimal(aLength, aDecimalPositions).toObject(someBytes);
            } catch (NumberFormatException e) {
                return new DataSpaceFileError(DataSpaceFileError.INVALID_PACKED_VALUE);
            }
            /*
             * The packed bytes of an even number of digits have room for one
             * digit more. jt400 reads it, too: then the value does not fit into
             * the data area.
             */
            if (value.precision() > aLength) {
                return new DataSpaceFileError(DataSpaceFileError.INVALID_PACKED_VALUE);
            }
            return null;
        }

        if (DATA_AREA_LOGICAL.equals(aDataAreaType)) {
            if (someBytes.length != 1) {
                return new DataSpaceFileError(DataSpaceFileError.WRONG_LENGTH, someBytes.length, 1);
            }
            if (someBytes[0] != LOGICAL_TRUE && someBytes[0] != LOGICAL_FALSE) {
                return new DataSpaceFileError(DataSpaceFileError.INVALID_LOGICAL_VALUE);
            }
            return null;
        }

        return new DataSpaceFileError(DataSpaceFileError.TYPE_UNKNOWN);
    }

    /**
     * Returns the number of bytes of a packed decimal value.
     *
     * @param digits - number of digits
     * @param aDecimalPositions - number of decimal positions
     * @return number of bytes
     */
    public static int getPackedByteLength(int digits, int aDecimalPositions) {
        return new AS400PackedDecimal(digits, aDecimalPositions).getByteLength();
    }

    /**
     * Returns the largest number of digits, that fits into a given number of
     * bytes of a packed decimal value.
     *
     * @param byteLength - number of bytes
     * @return number of digits
     */
    public static int getMaxPackedDigits(int byteLength) {
        return Math.min(byteLength * 2 - 1, MAX_DECIMAL_DIGITS);
    }

    /**
     * Returns whether a CCSID can be used for the text fields: it must be in
     * the range of 1 to 65533 and jt400 must know a converter for it. This is
     * how iRPGUnit reads the CCSID.
     *
     * @param aCcsid - CCSID to check
     * @return <code>true</code>, if the CCSID is valid
     */
    public static boolean isValidCcsid(int aCcsid) {

        if (aCcsid < MIN_CCSID || aCcsid > MAX_CCSID) {
            return false;
        }

        try {
            new CharConverter(aCcsid);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * Returns the canonical path of a file, which is the same for all paths of
     * a file, e.g. with another case on Windows or with "..".
     *
     * @param file - the file
     * @return canonical path, or the absolute path, if the canonical path
     *         cannot be determined
     */
    public static String getCanonicalPath(File file) {
        try {
            return file.getCanonicalPath();
        } catch (IOException e) {
            return file.getAbsolutePath();
        }
    }

    /**
     * Returns the properties file of a <code>.bin</code> file.
     *
     * @param binFile - the <code>.bin</code> file
     * @return the <code>.properties</code> file
     */
    public static File getPropertiesFile(File binFile) {

        String name = binFile.getName();
        if (name.toLowerCase().endsWith(EXTENSION_BIN)) {
            name = name.substring(0, name.length() - EXTENSION_BIN.length());
        }

        return new File(binFile.getParentFile(), name + EXTENSION_PROPERTIES);
    }

    /**
     * Returns the base name of a <code>.bin</code> file, that is the name
     * without the extension.
     *
     * @param binFile - the <code>.bin</code> file
     * @return base name
     */
    public static String getBaseName(File binFile) {

        String name = binFile.getName();
        if (name.toLowerCase().endsWith(EXTENSION_BIN)) {
            name = name.substring(0, name.length() - EXTENSION_BIN.length());
        }

        return name;
    }

    /**
     * Produces a file name from the name of an object. Characters, that Windows
     * does not allow in file names, are replaced by an underscore.
     *
     * @param anObjectName - name of the object
     * @return file name without extension
     */
    public static String toFileName(String anObjectName) {

        StringBuilder buffer = new StringBuilder();
        for (int i = 0; i < anObjectName.length(); i++) {
            char character = anObjectName.charAt(i);
            if (WINDOWS_FORBIDDEN_CHARACTERS.indexOf(character) >= 0 || character < ' ') {
                buffer.append('_');
            } else {
                buffer.append(character);
            }
        }

        return buffer.toString();
    }

    /**
     * Produces the properties of a new export: <code>ccsid</code> and the keys
     * of iSphere. The key <code>library</code> is never written.
     *
     * @param exportBy - value of key <code>export.by</code>
     * @param exportDate - value of key <code>export.date</code>
     * @return properties of a new export
     */
    public Properties createExportProperties(String exportBy, Date exportDate) {

        Properties exportProperties = new Properties();
        exportProperties.setProperty(KEY_CCSID, Integer.toString(ccsid));
        setIfNotEmpty(exportProperties, KEY_OBJECT_NAME, objectName);
        setIfNotEmpty(exportProperties, KEY_OBJECT_LIBRARY, objectLibrary);
        setDescribingKeys(exportProperties, exportBy, exportDate);
        setIfNotEmpty(exportProperties, KEY_OBJECT_TEXT, text);

        if (TYPE_USER_SPACE.equals(objectType)) {
            setIfNotEmpty(exportProperties, KEY_OBJECT_EXTENDED_ATTRIBUTE, extendedAttribute);
            if (autoExtend != null) {
                exportProperties.setProperty(KEY_USER_SPACE_AUTO_EXTEND, autoExtend.toString());
            }
            if (initialValue != null) {
                exportProperties.setProperty(KEY_USER_SPACE_INITIAL_VALUE, toHexByte(initialValue.intValue()));
            }
        }

        return exportProperties;
    }

    /**
     * Produces the properties to save the content back to the file, it was read
     * from. All keys of the original properties file are kept. Only the key
     * <code>ccsid</code> and the keys of iSphere, that describe the content,
     * are set.
     *
     * @param exportBy - value of key <code>export.by</code>
     * @param exportDate - value of key <code>export.date</code>
     * @return properties to write back
     */
    public Properties createWriteBackProperties(String exportBy, Date exportDate) {

        Properties writeBackProperties = new Properties();
        writeBackProperties.putAll(properties);
        writeBackProperties.setProperty(KEY_CCSID, Integer.toString(ccsid));
        setDescribingKeys(writeBackProperties, exportBy, exportDate);

        return writeBackProperties;
    }

    private void setDescribingKeys(Properties someProperties, String exportBy, Date exportDate) {

        someProperties.setProperty(KEY_OBJECT_TYPE, objectType);
        someProperties.setProperty(KEY_OBJECT_LENGTH, Integer.toString(getContentLength()));

        if (TYPE_DATA_AREA.equals(objectType)) {
            someProperties.setProperty(KEY_DATA_AREA_TYPE, dataAreaType);
            if (DATA_AREA_DECIMAL.equals(dataAreaType)) {
                someProperties.setProperty(KEY_DATA_AREA_DECIMAL_POSITIONS, Integer.toString(decimalPositions));
                BigDecimal value = getDecimalValue();
                if (value != null) {
                    someProperties.setProperty(KEY_DATA_AREA_VALUE, value.toPlainString());
                }
            } else if (DATA_AREA_LOGICAL.equals(dataAreaType)) {
                if (bytes.length == 1) {
                    someProperties.setProperty(KEY_DATA_AREA_VALUE, bytes[0] == LOGICAL_TRUE ? "1" : "0"); //$NON-NLS-1$ //$NON-NLS-2$
                }
            } else {
                someProperties.remove(KEY_DATA_AREA_DECIMAL_POSITIONS);
                someProperties.remove(KEY_DATA_AREA_VALUE);
            }
        } else {
            someProperties.remove(KEY_DATA_AREA_TYPE);
            someProperties.remove(KEY_DATA_AREA_DECIMAL_POSITIONS);
            someProperties.remove(KEY_DATA_AREA_VALUE);
        }

        someProperties.setProperty(KEY_EXPORT_DATE, formatDate(exportDate));
        someProperties.setProperty(KEY_EXPORT_BY, exportBy);
    }

    /**
     * Returns the length of the object: number of digits of a decimal data
     * area, otherwise the number of bytes.
     *
     * @return length of the object
     */
    public int getContentLength() {

        if (TYPE_DATA_AREA.equals(objectType) && DATA_AREA_DECIMAL.equals(dataAreaType)) {
            return length;
        }

        return bytes.length;
    }

    /**
     * Writes the bytes and the properties to a pair of files. Both files are
     * written to temporary files first, that replace the original files
     * afterwards. An existing file, that cannot be written, e.g. because it is
     * read-only, is not replaced.
     *
     * @param binFile - the <code>.bin</code> file
     * @param someBytes - bytes to write
     * @param someProperties - properties to write
     * @param comment - comment of the properties file
     * @throws IOException
     */
    public static void write(File binFile, byte[] someBytes, Properties someProperties, String comment) throws IOException {

        File propertiesFile = getPropertiesFile(binFile);

        File readOnlyFile = getReadOnlyFile(binFile);
        if (readOnlyFile != null) {
            throw new DataSpaceFileWriteException(DataSpaceFileWriteException.READ_ONLY, readOnlyFile, null);
        }

        File binTmpFile = new File(binFile.getPath() + EXTENSION_TMP);
        File propertiesTmpFile = new File(propertiesFile.getPath() + EXTENSION_TMP);

        try {
            writeBytes(binTmpFile, someBytes);
            writeProperties(propertiesTmpFile, someProperties, comment);
        } catch (IOException e) {
            binTmpFile.delete();
            propertiesTmpFile.delete();
            throw e;
        }

        try {
            replace(binTmpFile, binFile);
        } catch (IOException e) {
            propertiesTmpFile.delete();
            throw e;
        }

        replace(propertiesTmpFile, propertiesFile);
    }

    /**
     * Returns the file of a pair, that exists, but cannot be written, e.g.
     * because it is read-only.
     *
     * @param binFile - the <code>.bin</code> file
     * @return the <code>.bin</code> or the <code>.properties</code> file or
     *         <code>null</code>, if both can be written
     */
    public static File getReadOnlyFile(File binFile) {

        if (isReadOnly(binFile)) {
            return binFile;
        }

        File propertiesFile = getPropertiesFile(binFile);
        if (isReadOnly(propertiesFile)) {
            return propertiesFile;
        }

        return null;
    }

    private static boolean isReadOnly(File file) {
        return file.exists() && !file.canWrite();
    }

    private static void replace(File tmpFile, File file) throws IOException {

        if (file.exists() && !file.delete()) {
            throw new DataSpaceFileWriteException(DataSpaceFileWriteException.NOT_REPLACED, file, tmpFile);
        }

        if (!tmpFile.renameTo(file)) {
            throw new DataSpaceFileWriteException(DataSpaceFileWriteException.NOT_REPLACED, file, tmpFile);
        }
    }

    private static byte[] readBytes(File file) throws IOException {

        InputStream in = null;
        try {
            in = new FileInputStream(file);
            ByteArrayOutputStream out = new ByteArrayOutputStream((int)Math.min(file.length(), Integer.MAX_VALUE));
            byte[] buffer = new byte[65536];
            int count;
            while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
            }
            return out.toByteArray();
        } finally {
            close(in);
        }
    }

    private static Properties readProperties(File file) throws IOException {

        InputStream in = null;
        try {
            in = new FileInputStream(file);
            Properties someProperties = new Properties();
            someProperties.load(in);
            return someProperties;
        } finally {
            close(in);
        }
    }

    private static void writeBytes(File file, byte[] someBytes) throws IOException {

        OutputStream out = null;
        try {
            out = new FileOutputStream(file);
            out.write(someBytes);
        } finally {
            close(out);
        }
    }

    private static void writeProperties(File file, Properties someProperties, String comment) throws IOException {

        OutputStream out = null;
        try {
            out = new FileOutputStream(file);
            someProperties.store(out, comment);
        } finally {
            close(out);
        }
    }

    private static void close(InputStream in) {
        if (in != null) {
            try {
                in.close();
            } catch (IOException e) {
                // ignore
            }
        }
    }

    private static void close(OutputStream out) throws IOException {
        if (out != null) {
            out.close();
        }
    }

    /**
     * Formats a date as ISO-8601 with zone, e.g.
     * <code>2026-12-28T21:15:03+01:00</code>.
     *
     * @param date - date to format
     * @return formatted date
     */
    public static String formatDate(Date date) {
        String formatted = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ").format(date); //$NON-NLS-1$
        return formatted.substring(0, formatted.length() - 2) + ":" + formatted.substring(formatted.length() - 2); //$NON-NLS-1$
    }

    private static void setIfNotEmpty(Properties someProperties, String key, String value) {
        if (value != null && value.trim().length() > 0) {
            someProperties.setProperty(key, value);
        }
    }

    private static int parseInt(String value, int defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static Boolean parseBoolean(String value) {
        if (value == null) {
            return null;
        }
        if ("true".equalsIgnoreCase(value.trim())) { //$NON-NLS-1$
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(value.trim())) { //$NON-NLS-1$
            return Boolean.FALSE;
        }
        return null;
    }

    private static Integer parseHexByte(String value) {
        if (value == null || value.trim().length() != 2) {
            return null;
        }
        try {
            return Integer.valueOf(Integer.parseInt(value.trim(), 16));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String toHexByte(int value) {
        String hex = Integer.toHexString(value & 0xFF).toUpperCase();
        if (hex.length() == 1) {
            return "0" + hex; //$NON-NLS-1$
        }
        return hex;
    }

    private static String parseObjectType(String value) {
        if (value == null) {
            return null;
        }
        String type = value.trim().toUpperCase();
        if (TYPE_USER_SPACE.equals(type) || TYPE_DATA_AREA.equals(type)) {
            return type;
        }
        return null;
    }

    private static String parseDataAreaType(String value) {
        if (value == null) {
            return null;
        }
        String type = value.trim().toUpperCase();
        if (DATA_AREA_CHARACTER.equals(type) || DATA_AREA_DECIMAL.equals(type) || DATA_AREA_LOGICAL.equals(type)) {
            return type;
        }
        return null;
    }

    private static String trimToNull(String value) {
        if (value == null || value.trim().length() == 0) {
            return null;
        }
        return value.trim();
    }

    /**
     * Returns the decimal value of the bytes of a decimal data area.
     *
     * @return decimal value or <code>null</code>, if the bytes are not a valid
     *         packed decimal value of the length of the data area
     */
    public BigDecimal getDecimalValue() {
        if (length < 1 || decimalPositions < 0) {
            return null;
        }
        try {
            return (BigDecimal)new AS400PackedDecimal(length, decimalPositions).toObject(bytes);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public byte[] getBytes() {
        return bytes;
    }

    public void setBytes(byte[] someBytes) {
        this.bytes = someBytes;
    }

    public boolean hasPropertiesFile() {
        return hasPropertiesFile;
    }

    public int getCcsid() {
        return ccsid;
    }

    /**
     * Returns whether the file names a CCSID of its text fields, valid or not.
     * A file without properties or whose properties do not name a CCSID has
     * none, until {@link #setCcsid(int)} is called.
     *
     * @return <code>true</code>, if the file names a CCSID
     */
    public boolean hasCcsid() {
        return ccsid != UNKNOWN;
    }

    public void setCcsid(int aCcsid) {
        this.ccsid = aCcsid;
    }

    public String getObjectName() {
        return objectName;
    }

    public void setObjectName(String anObjectName) {
        this.objectName = anObjectName;
    }

    public String getObjectLibrary() {
        return objectLibrary;
    }

    public void setObjectLibrary(String anObjectLibrary) {
        this.objectLibrary = anObjectLibrary;
    }

    public String getObjectType() {
        return objectType;
    }

    public void setObjectType(String anObjectType) {
        this.objectType = anObjectType;
    }

    public String getText() {
        return text;
    }

    public void setText(String aText) {
        this.text = aText;
    }

    /**
     * Returns the length as found in the properties file: number of digits of a
     * decimal data area or number of bytes, otherwise -1.
     *
     * @return length
     */
    public int getLength() {
        return length;
    }

    public void setLength(int aLength) {
        this.length = aLength;
    }

    public String getExtendedAttribute() {
        return extendedAttribute;
    }

    public void setExtendedAttribute(String anExtendedAttribute) {
        this.extendedAttribute = anExtendedAttribute;
    }

    public Boolean getAutoExtend() {
        return autoExtend;
    }

    public void setAutoExtend(Boolean anAutoExtend) {
        this.autoExtend = anAutoExtend;
    }

    public Integer getInitialValue() {
        return initialValue;
    }

    public void setInitialValue(Integer anInitialValue) {
        this.initialValue = anInitialValue;
    }

    public String getDataAreaType() {
        return dataAreaType;
    }

    public void setDataAreaType(String aDataAreaType) {
        this.dataAreaType = aDataAreaType;
    }

    public int getDecimalPositions() {
        return decimalPositions;
    }

    public void setDecimalPositions(int aDecimalPositions) {
        this.decimalPositions = aDecimalPositions;
    }
}
