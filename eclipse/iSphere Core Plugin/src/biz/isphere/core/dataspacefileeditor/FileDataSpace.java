/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspacefileeditor;

import java.math.BigDecimal;

import com.ibm.as400.access.AS400PackedDecimal;
import com.ibm.as400.access.CharConverter;

import biz.isphere.core.Messages;
import biz.isphere.core.dataspace.DecimalDataAreaValue;
import biz.isphere.core.dataspace.DesignerBytes;
import biz.isphere.core.dataspace.IDataSpace;
import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.dataspaceeditor.CharacterDataAreaConverter;
import biz.isphere.core.internal.RemoteObject;
import biz.isphere.core.internal.exception.InvalidDecimalBytesException;
import biz.isphere.core.internal.exception.TextDoesNotFitException;

/**
 * Content of a data space object, that was read from a PC file. It does not
 * need a connection to an IBM i: the text fields are converted with the CCSID
 * of the file. The file stores decimal data areas packed and logical data areas
 * as x'F0'/x'F1', like on the IBM i. {@link #getBytes()} and
 * {@link #setBytes(byte[])} convert them to and from the representation of
 * {@link IDataSpace#getBytes()}, that the editor of objects of the IBM i uses
 * for the Data Space Editor Designer, too.
 */
public class FileDataSpace implements IDataSpace {

    private DataSpaceFile dataSpaceFile;

    public FileDataSpace(DataSpaceFile dataSpaceFile) {
        this.dataSpaceFile = dataSpaceFile;
    }

    public DataSpaceFile getDataSpaceFile() {
        return dataSpaceFile;
    }

    public String getObjectType() {
        return dataSpaceFile.getObjectType();
    }

    /**
     * Returns the data type. User spaces are treated like character data areas,
     * as by the editor of objects of the IBM i.
     */
    public String getDataType() {
        if (DataSpaceFile.TYPE_USER_SPACE.equals(getObjectType())) {
            return DataSpaceFile.DATA_AREA_CHARACTER;
        }
        return dataSpaceFile.getDataAreaType();
    }

    /**
     * Returns the object, the file was exported from, if the file knows it. The
     * object has no connection.
     */
    public RemoteObject getRemoteObject() {

        String name = dataSpaceFile.getObjectName();
        String library = dataSpaceFile.getObjectLibrary();
        String objectType = getObjectType();
        if (name == null || library == null || objectType == null) {
            return null;
        }

        return new RemoteObject((String)null, name, library, objectType, getText());
    }

    public String getText() {
        if (dataSpaceFile.getText() == null) {
            return ""; //$NON-NLS-1$
        }
        return dataSpaceFile.getText();
    }

    /**
     * Returns the length: number of digits of a decimal data area, otherwise
     * the number of bytes.
     */
    public int getLength() {
        return dataSpaceFile.getContentLength();
    }

    public String getLengthAsText() {
        if (isDecimal()) {
            return getLength() + ", " + getDecimalPositions(); //$NON-NLS-1$
        }
        return String.valueOf(getLength());
    }

    public int getTextLimit() {
        if (isDecimal()) {
            return DecimalDataAreaValue.getTextLimit(getLength(), getDecimalPositions());
        }
        return getLength();
    }

    public int getDecimalPositions() {
        return dataSpaceFile.getDecimalPositions();
    }

    /**
     * Returns the Java name of the encoding of the CCSID of the file, for
     * character data areas and user spaces.
     */
    public String getCCSIDEncoding() throws Exception {
        if (isDecimal() || isLogical()) {
            return null;
        }
        return getConverter().getEncoding();
    }

    /**
     * Returns the converter of the CCSID of the file for character data areas
     * and user spaces. It converts like jt400 for an object of the IBM i, also
     * with a bidi CCSID.
     */
    public CharacterDataAreaConverter getCharacterDataAreaConverter() throws Exception {
        if (isDecimal() || isLogical()) {
            return null;
        }
        return new CharacterDataAreaConverter(dataSpaceFile.getCcsid());
    }

    public String getStringValue() {
        try {
            return getCharacterDataAreaConverter().toText(dataSpaceFile.getBytes());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Converts the text with the CCSID of the file and fills it up with blanks
     * to the length of the data area, see
     * {@link CharacterDataAreaConverter#toBytes(String, int)}.
     */
    public Throwable setValue(String aValue) {
        try {

            CharacterDataAreaConverter converter = getCharacterDataAreaConverter();
            int length = dataSpaceFile.getBytes().length;
            dataSpaceFile.setBytes(converter.toBytes(aValue, length));
            return null;

        } catch (TextDoesNotFitException e) {
            return new IllegalArgumentException(Messages.bind(Messages.DataSpaceFile_Text_does_not_fit_A_B,
                new Object[] { Integer.toString(e.getNeededBytes()), Integer.toString(e.getLength()) }));
        } catch (Exception e) {
            return e;
        }
    }

    public BigDecimal getDecimalValue() {
        return dataSpaceFile.getDecimalValue();
    }

    public Throwable setValue(BigDecimal aValue) {
        try {
            dataSpaceFile.setBytes(new AS400PackedDecimal(dataSpaceFile.getLength(), dataSpaceFile.getDecimalPositions()).toBytes(aValue));
            return null;
        } catch (Exception e) {
            return e;
        }
    }

    public Boolean getBooleanValue() {
        byte[] bytes = dataSpaceFile.getBytes();
        if (bytes.length != 1) {
            return null;
        }
        return Boolean.valueOf(bytes[0] == DataSpaceFile.LOGICAL_TRUE);
    }

    public Throwable setValue(Boolean aValue) {
        dataSpaceFile.setBytes(new byte[] { aValue.booleanValue() ? DataSpaceFile.LOGICAL_TRUE : DataSpaceFile.LOGICAL_FALSE });
        return null;
    }

    /**
     * Returns the bytes in the representation of {@link IDataSpace#getBytes()}:
     * the bytes of the file for user spaces and character data areas, the value
     * zoned like an RPG subfield of type ZONED for decimal data areas and
     * <code>1</code> or <code>0</code> for logical data areas.
     */
    public byte[] getBytes() throws Throwable {

        if (isDecimal()) {
            return DesignerBytes.fromDecimal(getDecimalValue(), getLength(), getDecimalPositions());
        } else if (isLogical()) {
            return DesignerBytes.fromBoolean(getBooleanValue().booleanValue());
        } else {
            return dataSpaceFile.getBytes().clone();
        }
    }

    /**
     * Sets the bytes in the representation of {@link IDataSpace#getBytes()}. A
     * user space takes any length, the length of a character data area is
     * fixed. The zoned value of a decimal data area is stored packed, the value
     * of a logical data area as x'F0'/x'F1'.
     *
     * @throws InvalidDecimalBytesException, if the bytes of a decimal data area
     *         are not a zoned decimal value; the file stays unchanged
     */
    public void setBytes(byte[] bytes) throws Throwable {

        if (isDecimal()) {
            BigDecimal value;
            try {
                value = DesignerBytes.toDecimal(bytes, getLength(), getDecimalPositions());
            } catch (NumberFormatException e) {
                throw new InvalidDecimalBytesException(bytes, getLength(), getDecimalPositions(), e);
            }
            Throwable exception = setValue(value);
            if (exception != null) {
                throw exception;
            }
        } else if (isLogical()) {
            setValue(Boolean.valueOf(DesignerBytes.toBoolean(bytes)));
        } else {
            if (!DataSpaceFile.TYPE_USER_SPACE.equals(getObjectType()) && bytes.length != dataSpaceFile.getBytes().length) {
                throw new IllegalArgumentException(Messages.bind(Messages.DataSpaceFile_Error_wrong_length_A_B,
                    new Object[] { Integer.toString(bytes.length), Integer.toString(dataSpaceFile.getBytes().length) }));
            }
            dataSpaceFile.setBytes(bytes.clone());
        }
    }

    private CharConverter getConverter() throws Exception {
        return new CharConverter(dataSpaceFile.getCcsid());
    }

    private boolean isDecimal() {
        return DataSpaceFile.TYPE_DATA_AREA.equals(getObjectType()) && DataSpaceFile.DATA_AREA_DECIMAL.equals(dataSpaceFile.getDataAreaType());
    }

    private boolean isLogical() {
        return DataSpaceFile.TYPE_DATA_AREA.equals(getObjectType()) && DataSpaceFile.DATA_AREA_LOGICAL.equals(dataSpaceFile.getDataAreaType());
    }

    @Override
    public String toString() {
        return getObjectType() + " " + getDataType(); //$NON-NLS-1$
    }
}
