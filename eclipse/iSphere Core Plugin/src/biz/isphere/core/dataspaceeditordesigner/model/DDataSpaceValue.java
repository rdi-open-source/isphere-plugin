/*******************************************************************************
 * Copyright (c) 2012-2014 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspaceeditordesigner.model;

import java.io.CharConversionException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;

import biz.isphere.base.internal.ByteHelper;
import biz.isphere.base.internal.StringHelper;
import biz.isphere.core.dataspace.DesignerBytes;
import biz.isphere.core.dataspace.rse.AbstractWrappedDataSpace;
import biz.isphere.core.dataspace.rse.DE;
import biz.isphere.core.dataspaceeditor.CharacterDataAreaConverter;
import biz.isphere.core.internal.RemoteObject;
import biz.isphere.core.internal.exception.TextDoesNotFitException;
import biz.isphere.core.internal.exception.UnknownCharacterException;
import biz.isphere.core.internal.exception.ValueTooLargeException;

/**
 * This class serves as the data provider for the data space editors. It does
 * not now anything about of the source of the data, such as data areas and user
 * spaces, but works on their byte data.
 * <p>
 * In terms of iSphere 'data space objects' are data areas and user spaces. The
 * term 'data space object' is a made-up of 'Data Area' and 'User Space'.
 */
public class DDataSpaceValue {

    private static final String IDEOGRAPHIC_SPACE = "\u3000"; //$NON-NLS-1$

    private CharacterDataAreaConverter converter;
    private byte[] bytes;
    private String dataType;

    private RemoteObject remoteObject;

    /**
     * Creates the value of a data space, whose fields the Data Space Editor
     * Designer shows.
     *
     * @param remoteObject - data space
     * @param converter - converter of the text and yes/no fields, as
     *        {@link biz.isphere.core.dataspace.IDataSpace#getCharacterDataAreaConverter()}
     *        returns it, also with the string type of a bidi CCSID, or
     *        <code>null</code> for a decimal or logical data area; decimal
     *        fields are zoned and need no converter
     * @param bytes - bytes of the data space
     * @return value of the data space
     */
    public static DDataSpaceValue getCharacterInstance(RemoteObject remoteObject, CharacterDataAreaConverter converter, byte[] bytes) {
        DDataSpaceValue dataArea = new DDataSpaceValue(remoteObject, AbstractWrappedDataSpace.CHARACTER, converter, bytes);
        return dataArea;
    }

    // public static DDataSpaceValue getDecimalInstance(byte[] bytes) throws
    // UnsupportedEncodingException {
    // DDataSpaceValue dataArea = new
    // DDataSpaceValue(AbstractWrappedDataSpace.DECIMAL, bytes);
    // return dataArea;
    // }
    //
    // public static DDataSpaceValue getLogicalInstance(byte[] bytes) throws
    // UnsupportedEncodingException {
    // DDataSpaceValue dataArea = new
    // DDataSpaceValue(AbstractWrappedDataSpace.LOGICAL, bytes);
    // return dataArea;
    // }

    private DDataSpaceValue(RemoteObject remoteObject, String dataType, CharacterDataAreaConverter converter, byte[] bytes) {
        this.converter = converter;
        this.bytes = bytes;

        this.remoteObject = remoteObject;
        this.dataType = dataType;
    }

    public String getConnection() {
        return remoteObject.getConnectionName();
    }

    public String getName() {
        return remoteObject.getName();
    }

    public String getLibrary() {
        return remoteObject.getLibrary();
    }

    public String getObjectType() {
        return remoteObject.getObjectType();
    }

    public String getDescrption() {
        return remoteObject.getDescription();
    }

    public RemoteObject getRemoteObject() {
        return remoteObject;
    }

    public byte[] getBytes() {
        return bytes;
    }

    public Boolean getBoolean(int offset, int length) {
        ensureLogicalType();
        String data = convertByteArrayToString(bytes, offset, length);
        return convertStringToBoolean(data);
    }

    /**
     * Converts the boolean value to the bytes of the field: <code>1</code> or
     * <code>0</code>, converted and filled up like a text, see
     * {@link #setString(String, int, int)}.
     *
     * @param value - value of the field
     * @param offset - offset of the field
     * @param length - length of the field
     * @throws UnknownCharacterException, if the CCSID does not know the digit,
     *         e.g. a pure DBCS CCSID
     * @throws TextDoesNotFitException, if the digit does not fit into the bytes
     *         of the field, e.g. in CCSID 1200
     * @throws CharConversionException, if the value cannot be converted
     */
    public void setBoolean(Boolean value, int offset, int length) throws CharConversionException {
        ensureLogicalType();
        putText(convertBooleanToString(value), offset, length);
    }

    /**
     * Returns whether the bytes are a boolean value, that
     * {@link #getBoolean(int, int)} returns as it is: <code>1</code> or
     * <code>0</code>. For any other bytes, e.g. <code>Y</code>,
     * {@link #getBoolean(int, int)} returns <code>false</code>.
     *
     * @param offset - offset of the value
     * @param length - length of the value
     * @return <code>true</code>, if the bytes are <code>1</code> or
     *         <code>0</code>, otherwise <code>false</code>
     */
    public boolean isBooleanValue(int offset, int length) {
        ensureLogicalType();
        String data = convertByteArrayToString(bytes, offset, length);
        return DE.BOOLEAN_TRUE_1.equals(data) || DE.BOOLEAN_FALSE_0.equals(data);
    }

    public String getString(int offset, int length) {
        ensureCharcaterType();
        return convertByteArrayToString(bytes, offset, length);
    }

    /**
     * Converts the text to the bytes of the field. The length of the field is
     * counted in bytes: the converted text is filled up with blanks of the
     * CCSID to the length of the field, see
     * {@link CharacterDataAreaConverter#toBytes(String, int)}. So a text of a
     * mixed, DBCS or Unicode CCSID fits, as long as its bytes fit.
     * <p>
     * A text with a character, that the CCSID does not know, is refused and the
     * bytes stay unchanged: jt400 would save the character without an error as
     * the substitution character x'3F' or as another character. A text, that
     * does not fit, is refused, too.
     * <p>
     * Without a converter, the text is converted with the default charset of
     * the JVM and filled up to <code>length</code> characters.
     *
     * @param value - text of the field
     * @param offset - offset of the field
     * @param length - length of the field in bytes
     * @throws UnknownCharacterException, if the CCSID does not know a character
     *         of the text
     * @throws TextDoesNotFitException, if the text does not fit into the bytes
     *         of the field
     * @throws CharConversionException, if the text cannot be converted
     */
    public void setString(String value, int offset, int length) throws CharConversionException {
        ensureCharcaterType();
        putText(value, offset, length);
    }

    /**
     * Returns whether {@link #setString(String, int, int)} writes a text to the
     * bytes, that the field has, e.g. the text, that a text control shows for
     * the field. It does not, if the text control cut off or changed a
     * character, e.g. a hexadecimal zero or a line feed, or if the bytes
     * contain a byte, that the CCSID does not define.
     *
     * @param text - text, e.g. the text of the text control of the field
     * @param offset - offset of the field
     * @param length - length of the field in bytes
     * @return <code>true</code>, if the bytes do not change, otherwise, if the
     *         text cannot be converted or does not fit and if the field is
     *         beyond the end of the bytes <code>false</code>
     */
    public boolean isStringRoundTripExact(String text, int offset, int length) {

        try {

            byte[] fieldBytes = toFieldBytes(text, length);
            for (int i = 0; i < length; i++) {
                if (fieldBytes[i] != bytes[offset + i]) {
                    return false;
                }
            }

            return true;

        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Removes the blanks at the end of the text of a field, that a text control
     * does not need to show: white space and the blank, that
     * {@link #setString(String, int, int)} fills up a field with, also U+3000
     * of a pure DBCS CCSID, e.g. 835.
     *
     * @param text - text of the field
     * @return text without trailing blanks
     */
    public String trimR(String text) {

        String trimmed = StringHelper.trimR(text);
        if (converter != null && IDEOGRAPHIC_SPACE.equals(converter.getBlankCharacter())) {
            trimmed = trimmed.replaceAll("[\\s\u3000]+$", ""); //$NON-NLS-1$ //$NON-NLS-2$
        }

        return trimmed;
    }

    public byte getTiny(int offset, int length) {
        ensureCharcaterType();
        byte[] intBytes = ByteHelper.copyOfRange(bytes, offset, length);
        return ByteBuffer.wrap(intBytes).get();
    }

    public void setTiny(byte value, int offset, int length) {
        ensureCharcaterType();
        ByteBuffer buffer = ByteBuffer.allocate(length);
        buffer.put(value);
        replaceBytes(buffer, offset, length);
    }

    public short getShort(int offset, int length) {
        ensureCharcaterType();
        byte[] intBytes = ByteHelper.copyOfRange(bytes, offset, length);
        return ByteBuffer.wrap(intBytes).getShort();
    }

    public void setShort(short value, int offset, int length) {
        ensureCharcaterType();
        ByteBuffer buffer = ByteBuffer.allocate(length);
        buffer.putShort(value);
        replaceBytes(buffer, offset, length);
    }

    public int getInteger(int offset, int length) {
        ensureCharcaterType();
        byte[] intBytes = ByteHelper.copyOfRange(bytes, offset, length);
        return ByteBuffer.wrap(intBytes).getInt();
    }

    public void setInteger(int value, int offset, int length) {
        ensureCharcaterType();
        ByteBuffer buffer = ByteBuffer.allocate(length);
        buffer.putInt(value);
        replaceBytes(buffer, offset, length);
    }

    public long getLongInteger(int offset, int length) {
        ensureCharcaterType();
        byte[] intBytes = ByteHelper.copyOfRange(bytes, offset, length);
        return ByteBuffer.wrap(intBytes).getLong();
    }

    public void setLongInteger(long value, int offset, int length) {
        ensureCharcaterType();
        ByteBuffer buffer = ByteBuffer.allocate(length);
        buffer.putLong(value);
        replaceBytes(buffer, offset, length);
    }

    /**
     * Returns the value of a decimal field. The bytes are zoned like an RPG
     * subfield of type ZONED and read as RPG reads them, whatever the
     * converter, see {@link DesignerBytes#toDecimal(byte[], int, int, int)}.
     *
     * @param offset - offset of the field
     * @param length - total number of digits of the field
     * @param fraction - number of decimal positions of the field
     * @return value of the field
     * @throws NumberFormatException, if the bytes are not a zoned decimal value
     */
    public BigDecimal getDecimal(int offset, int length, int fraction) {
        ensureDecimalType();
        return DesignerBytes.toDecimal(bytes, offset, length, fraction);
    }

    /**
     * Writes the value to the bytes of a decimal field, zoned like an RPG
     * subfield of type ZONED, whatever the converter, see
     * {@link DesignerBytes#fromDecimal(BigDecimal, int, int)}. A value, that
     * does not fit, is refused and the bytes stay unchanged.
     *
     * @param value - value of the field
     * @param offset - offset of the field
     * @param length - total number of digits of the field
     * @param fraction - number of decimal positions of the field
     * @throws ValueTooLargeException, if the value has more integer or decimal
     *         positions than the field
     */
    public void setDecimal(BigDecimal value, int offset, int length, int fraction) throws ValueTooLargeException {
        ensureDecimalType();

        byte[] fieldBytes;
        try {
            fieldBytes = DesignerBytes.fromDecimal(value, length, fraction);
        } catch (IllegalArgumentException e) {
            throw new ValueTooLargeException(value, e);
        }

        System.arraycopy(fieldBytes, 0, bytes, offset, length);
    }

    /**
     * Returns whether {@link #setDecimal(BigDecimal, int, int, int)} writes the
     * value, that {@link #getDecimal(int, int, int)} returns, to the bytes,
     * that the field has. It does not, if RPG reads the bytes, but the designer
     * would write other bytes, e.g. the sign C or the old form
     * <code>0-150</code>, that older versions of iSphere wrote and that RPG
     * reads as 1.50, or if the bytes are not a zoned decimal value, see
     * {@link DesignerBytes#isCanonicalDecimal(byte[], int, int, int)}.
     *
     * @param offset - offset of the field
     * @param length - total number of digits of the field
     * @param fraction - number of decimal positions of the field
     * @return <code>true</code>, if the bytes do not change, otherwise
     *         <code>false</code>
     */
    public boolean isDecimalRoundTripExact(int offset, int length, int fraction) {
        ensureDecimalType();
        return DesignerBytes.isCanonicalDecimal(bytes, offset, length, fraction);
    }

    private String convertByteArrayToString(byte[] bytes, int offset, int length) {
        if (converter == null) {
            return convertByteArrayToStringRaw(bytes, offset, length);
        } else {
            return converter.toText(bytes, offset, length);
        }
    }

    private String convertByteArrayToStringRaw(byte[] bytes, int offset, int length) {
        return new String(ByteHelper.copyOfRange(bytes, offset, length));
    }

    /**
     * Puts the text into the bytes of a field. A text with a character, that
     * the CCSID does not know, and a text, that does not fit, is refused, and
     * the bytes stay unchanged.
     */
    private void putText(String text, int offset, int length) throws CharConversionException {

        if (converter != null) {
            int index = converter.indexOfUnknownCharacter(text);
            if (index >= 0) {
                throw new UnknownCharacterException(text.codePointAt(index), converter.getCcsid());
            }
        }

        byte[] fieldBytes = toFieldBytes(text, length);
        System.arraycopy(fieldBytes, 0, bytes, offset, length);
    }

    /**
     * Returns the bytes of a field for a text: converted with the converter and
     * filled up with blanks of the CCSID in bytes, or without converter filled
     * up to <code>length</code> characters and converted with the default
     * charset of the JVM.
     */
    private byte[] toFieldBytes(String text, int length) throws TextDoesNotFitException {

        if (converter != null) {
            return converter.toBytes(text, length);
        }

        byte[] dataBytes = StringHelper.getFixLength(text, length).getBytes();
        byte[] fieldBytes = new byte[length];
        System.arraycopy(dataBytes, 0, fieldBytes, 0, length);

        return fieldBytes;
    }

    private Boolean convertStringToBoolean(String data) {
        if (DE.BOOLEAN_TRUE_1.equals(data)) {
            return Boolean.TRUE;
        } else {
            return Boolean.FALSE;
        }
    }

    private String convertBooleanToString(Boolean boolValue) {
        if (boolValue) {
            return DE.BOOLEAN_TRUE_1;
        } else {
            return DE.BOOLEAN_FALSE_0;
        }
    }

    private void ensureLogicalType() {
        if (!AbstractWrappedDataSpace.LOGICAL.equals(dataType) && !AbstractWrappedDataSpace.CHARACTER.equals(dataType)) {
            throw new IllegalAccessError("getBoolean not allowed for type: " + dataType);
        }
    }

    private void ensureDecimalType() {
        if (!AbstractWrappedDataSpace.DECIMAL.equals(dataType) && !AbstractWrappedDataSpace.CHARACTER.equals(dataType)) {
            throw new IllegalAccessError("getBoolean not allowed for type: " + dataType);
        }
    }

    private void ensureCharcaterType() {
        if (!AbstractWrappedDataSpace.CHARACTER.equals(dataType)) {
            throw new IllegalAccessError("getBoolean not allowed for type: " + dataType);
        }
    }

    private void replaceBytes(ByteBuffer buffer, int offset, int length) {
        byte[] newBytes = new byte[length];
        buffer.position(0);
        buffer.get(newBytes, 0, length);
        for (int i = 0; i < length; i++) {
            bytes[offset + i] = newBytes[i];
        }
    }
}
