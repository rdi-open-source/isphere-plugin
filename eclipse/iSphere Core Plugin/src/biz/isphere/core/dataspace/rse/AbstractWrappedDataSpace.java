/*******************************************************************************
 * Copyright (c) 2012-2023 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.rse;

import java.math.BigDecimal;

import com.ibm.as400.access.AS400;
import com.ibm.as400.access.CharacterDataArea;
import com.ibm.as400.access.DataArea;
import com.ibm.as400.access.DecimalDataArea;
import com.ibm.as400.access.LogicalDataArea;
import com.ibm.as400.access.QSYSObjectPathName;
import com.ibm.as400.access.UserSpace;

import biz.isphere.base.internal.StringHelper;
import biz.isphere.core.ISpherePlugin;
import biz.isphere.core.Messages;
import biz.isphere.core.dataspace.DecimalDataAreaValue;
import biz.isphere.core.dataspace.DesignerBytes;
import biz.isphere.core.dataspace.IDataSpace;
import biz.isphere.core.dataspaceeditor.CharacterDataAreaConverter;
import biz.isphere.core.dataspaceeditor.QWCRDTAA;
import biz.isphere.core.internal.ISeries;
import biz.isphere.core.internal.RemoteObject;
import biz.isphere.core.internal.exception.IllegalMethodAccessException;
import biz.isphere.core.internal.exception.InvalidDecimalBytesException;

public abstract class AbstractWrappedDataSpace implements IDataSpace {

    public static final String CHARACTER = "*CHAR"; //$NON-NLS-1$
    public static final String DECIMAL = "*DEC"; //$NON-NLS-1$
    public static final String LOGICAL = "*LGL"; //$NON-NLS-1$

    private AS400 as400;
    private RemoteObject remoteObject;
    private String dataType;
    private String text;
    private Object dataSpaceObject;

    public AbstractWrappedDataSpace(RemoteObject remoteObject) throws Exception {
        initialize(getSystem(remoteObject.getConnectionName()), remoteObject);
    }

    public AbstractWrappedDataSpace(AS400 as400, RemoteObject remoteObject) {
        initialize(as400, remoteObject);
    }

    private void initialize(AS400 as400, RemoteObject remoteObject) {
        this.as400 = as400;
        this.remoteObject = remoteObject;
        this.dataType = retrieveDataSpaceType(as400, remoteObject);
        this.text = retrieveDescription(as400, remoteObject);
        if (this.dataType != null) {
            this.dataSpaceObject = getOrLoadDataSpace();
        }
    }

    protected abstract AS400 getSystem(String connectionName) throws Exception;

    public String getConnection() {
        return remoteObject.getConnectionName();
    }

    public String getName() {
        return remoteObject.getName();
    }

    public String getLibrary() {
        return remoteObject.getLibrary();
    }

    public String getText() {
        return text;
    }

    public String getObjectType() {
        return remoteObject.getObjectType();
    }

    public RemoteObject getRemoteObject() {
        return remoteObject;
    }

    public String getDataType() {
        return dataType;
    }

    public String getLengthAsText() {
        if (DECIMAL.equals(getDataType())) {
            return getLength() + ", " + getDecimalPositions(); //$NON-NLS-1$
        } else {
            return String.valueOf(getLength());
        }
    }

    public int getTextLimit() {
        if (DECIMAL.equals(getDataType())) {
            return DecimalDataAreaValue.getTextLimit(getLength(), getDecimalPositions());
        }
        return getLength();
    }

    /**
     * Returns the length of the space object.
     * <p>
     * Valid for basing objects:
     * <ul>
     * <li>Data Area (*DTAARA *ALL)</li>
     * <li>user Space (*USRSPC)</li>
     * </ul>
     * 
     * @return length
     */
    public int getLength() {
        try {
            return getLengthInternal(getOrLoadDataSpace());
        } catch (Exception e) {
            ISpherePlugin.logError("Failed to retrieve data area value.", e); //$NON-NLS-1$
        }
        return -1;
    }

    /**
     * Returns the number of digits of the space object.
     * <p>
     * Valid for basing objects:
     * <ul>
     * <li>Data Area (*DTAARA *DEC)</li>
     * </ul>
     * 
     * @return number of digits
     */
    public int getDigits() {
        if (!(getOrLoadDataSpace() instanceof DecimalDataArea)) {
            throw produceIllegalMethodAccessException("getDigits()"); //$NON-NLS-1$
        }
        return getLength() - getDecimalPositions();
    }

    /**
     * Returns the number of decimal positions of the space object.
     * <p>
     * Valid for basing objects:
     * <ul>
     * <li>Data Area (*DTAARA *DEC)</li>
     * </ul>
     * 
     * @return number of decimal positions
     */
    public int getDecimalPositions() {
        if (!(getOrLoadDataSpace() instanceof DecimalDataArea)) {
            throw produceIllegalMethodAccessException("getDecimalPositions()"); //$NON-NLS-1$
        }

        try {
            return ((DecimalDataArea)getOrLoadDataSpace()).getDecimalPositions();
        } catch (Exception e) {
            ISpherePlugin.logError("Failed to retrieve data area value.", e); //$NON-NLS-1$
        }
        return -1;
    }

    /**
     * Returns the character encoding of the space object.
     * <p>
     * For now this method always returns <code>null</code>.
     * 
     * @return encoding of the space object
     * @throws Exception
     */
    public String getCCSIDEncoding() throws Exception {
        if (isDataArea()) {
            if (AbstractWrappedDataSpace.CHARACTER.equals(getDataType())) {
                return ((CharacterDataArea)getOrLoadDataSpace()).getSystem().getJobCCSIDEncoding();
            } else {
                return null;
            }
        } else {
            return ((UserSpace)getOrLoadDataSpace()).getSystem().getJobCCSIDEncoding();
        }
    }

    /**
     * Returns the converter of the text of a character data area. jt400 reads
     * and writes the text with the CCSID of the job.
     *
     * @return converter or <code>null</code> for a decimal or logical data area
     * @throws Exception, if the CCSID is not supported
     */
    public CharacterDataAreaConverter getCharacterDataAreaConverter() throws Exception {
        if (!CHARACTER.equals(getDataType())) {
            return null;
        }
        return new CharacterDataAreaConverter(as400.getCcsid(), as400);
    }

    /**
     * Returns the string value of the space object.
     * <p>
     * Valid for basing objects:
     * <ul>
     * <li>Data Area (*DTAARA *CHAR)</li>
     * </ul>
     * 
     * @return value of the space object as <code>String</code>.
     */
    public String getStringValue() {
        if (!(getOrLoadDataSpace() instanceof CharacterDataArea)) {
            throw produceIllegalMethodAccessException("getStringValue()"); //$NON-NLS-1$
        }

        try {
            String value = ((CharacterDataArea)getOrLoadDataSpace()).read();
            if (value.length() > getLength()) {
                return value.substring(0, getLength());
            }
            return value;
        } catch (Exception e) {
            ISpherePlugin.logError("Failed to retrieve data area value.", e); //$NON-NLS-1$
        }
        return null;
    }

    /**
     * Sets the string value of the space object.
     * <p>
     * Valid for basing objects:
     * <ul>
     * <li>Data Area (*DTAARA *CHAR)</li>
     * </ul>
     * 
     * @param aValue - String value of the space object
     */
    public Throwable setValue(String aValue) {
        if (!(getOrLoadDataSpace() instanceof CharacterDataArea)) {
            throw produceIllegalMethodAccessException("setValue(String)"); //$NON-NLS-1$
        }

        try {
            aValue = StringHelper.doubleQuotes(aValue);
            ((CharacterDataArea)getOrLoadDataSpace()).write(aValue);
            return null;
        } catch (Throwable e) {
            return handleSaveError("Failed to save character data area value.", e); //$NON-NLS-1$
        }
    }

    /**
     * Returns the decimal value of the space object.
     * <p>
     * Valid for basing objects:
     * <ul>
     * <li>Data Area (*DTAARA *DEC)</li>
     * </ul>
     * 
     * @return value of the space object as <code>BigDecimal</code>.
     */
    public BigDecimal getDecimalValue() {
        if (!(getOrLoadDataSpace() instanceof DecimalDataArea)) {
            throw produceIllegalMethodAccessException("getDecimalValue()"); //$NON-NLS-1$
        }

        try {
            return ((DecimalDataArea)getOrLoadDataSpace()).read();
        } catch (Exception e) {
            ISpherePlugin.logError("Failed to retrieve decimal data area value.", e); //$NON-NLS-1$
        }

        return null;
    }

    /**
     * Sets the decimal value of the space object.
     * <p>
     * Valid for basing objects:
     * <ul>
     * <li>Data Area (*DTAARA *DEC)</li>
     * </ul>
     * 
     * @param aValue - Decimal value of the space object
     */
    public Throwable setValue(BigDecimal aValue) {
        if (!(getOrLoadDataSpace() instanceof DecimalDataArea)) {
            throw produceIllegalMethodAccessException("setValue(BigDecimal)"); //$NON-NLS-1$
        }

        try {
            writeDecimalValue(aValue);
            return null;
        } catch (Throwable e) {
            return handleSaveError("Failed to save decimal data area value.", e); //$NON-NLS-1$
        }
    }

    private void writeDecimalValue(BigDecimal aValue) throws Exception {
        DecimalDataAreaValue.write(as400, getLibrary(), getName(), aValue);
    }

    /**
     * Returns the boolean value of the space object.
     * <p>
     * Valid for basing objects:
     * <ul>
     * <li>Data Area (*DTAARA *LGL)</li>
     * </ul>
     * 
     * @return value of the space object as <code>Boolean</code>.
     */
    public Boolean getBooleanValue() {
        if (!(getOrLoadDataSpace() instanceof LogicalDataArea)) {
            throw produceIllegalMethodAccessException("getBooleanValue()"); //$NON-NLS-1$
        }

        try {
            return ((LogicalDataArea)getOrLoadDataSpace()).read();
        } catch (Exception e) {
            ISpherePlugin.logError("Failed to retrieve boolean data area value.", e); //$NON-NLS-1$
        }
        return null;
    }

    /**
     * Sets the boolean value of the space object.
     * <p>
     * Valid for basing objects:
     * <ul>
     * <li>Data Area (*DTAARA *LGL)</li>
     * </ul>
     * 
     * @param aValue - Boolean value of the space object
     */
    public Throwable setValue(Boolean aValue) {
        if (!(getOrLoadDataSpace() instanceof LogicalDataArea)) {
            throw produceIllegalMethodAccessException("setValue(Boolean)"); //$NON-NLS-1$
        }

        try {
            writeBooleanValue(aValue);
            return null;
        } catch (Throwable e) {
            return handleSaveError("Failed to save boolean data area value.", e); //$NON-NLS-1$
        }
    }

    private void writeBooleanValue(Boolean aValue) throws Exception {
        ((LogicalDataArea)getOrLoadDataSpace()).write(aValue);
    }

    /**
     * Returns the byte value of the space object.
     * <p>
     * Valid for basing objects:
     * <ul>
     * <li>Data Area (*DTAARA *ALL)</li>
     * <li>User Space (*USRSPC)</li>
     * </ul>
     * 
     * @return value of the space object as <code>byte</code>.
     */
    public byte[] getBytes() throws Throwable {

        if (isDataArea()) {
            return getDataAreaBytes();
        } else {
            return getUserSpaceBytes();
        }
    }

    public void setBytes(byte[] bytes) throws Throwable {

        if (isDataArea()) {
            setDataAreaBytes(bytes);
        } else {
            setUserSpaceBytes(bytes);
        }
    }

    protected abstract byte[] loadCharacterDataAreaBytes(CharacterDataArea characterDataArea) throws Exception;

    protected abstract void saveCharacterDataAreaBytes(CharacterDataArea characterDataArea, byte[] bytes) throws Exception;

    private byte[] getDataAreaBytes() throws Throwable {

        byte[] bytes;
        String type = getDataType();
        if (CHARACTER.equals(type)) {
            CharacterDataArea characterDataArea = (CharacterDataArea)getOrLoadDataSpace();
            bytes = loadCharacterDataAreaBytes(characterDataArea);
        } else if (DECIMAL.equals(type)) {
            DecimalDataArea decimalDataArea = (DecimalDataArea)getOrLoadDataSpace();
            bytes = DesignerBytes.fromDecimal(decimalDataArea.read(), decimalDataArea.getLength(), decimalDataArea.getDecimalPositions());
        } else if (LOGICAL.equals(type)) {
            bytes = DesignerBytes.fromBoolean(((LogicalDataArea)getOrLoadDataSpace()).read());
        } else {
            throw produceIllegalMethodAccessException("getDataAreaBytes()"); //$NON-NLS-1$
        }

        return bytes;
    }

    /**
     * Writes the bytes to the data area. Every error is thrown and not logged
     * here: the caller of setBytes() reports it. The bytes of a decimal data
     * area, that are not a zoned decimal value, are refused with an
     * {@link InvalidDecimalBytesException} before the data area is written.
     */
    private void setDataAreaBytes(byte[] bytes) throws Throwable {

        String type = getDataType();
        if (CHARACTER.equals(type)) {
            /*
             * jt400 writes the length of the data area and cuts a longer array
             * off without an error (tested 2026-12-29).
             */
            if (bytes.length != getLength()) {
                throw new IllegalArgumentException(
                    Messages.bind(Messages.DataSpaceFile_Error_wrong_length_A_B, Integer.toString(bytes.length), Integer.toString(getLength())));
            }
            CharacterDataArea characterDataArea = (CharacterDataArea)getOrLoadDataSpace();
            saveCharacterDataAreaBytes(characterDataArea, bytes);
        } else if (DECIMAL.equals(type)) {
            BigDecimal value;
            try {
                value = DesignerBytes.toDecimal(bytes, getLength(), getDecimalPositions());
            } catch (NumberFormatException e) {
                throw new InvalidDecimalBytesException(bytes, getLength(), getDecimalPositions(), e);
            }
            writeDecimalValue(value);
        } else if (LOGICAL.equals(type)) {
            writeBooleanValue(Boolean.valueOf(DesignerBytes.toBoolean(bytes)));
        } else {
            throw produceIllegalMethodAccessException("getDataAreaBytes()"); //$NON-NLS-1$
        }
    }

    private byte[] getUserSpaceBytes() throws Throwable {

        byte[] bytes;
        UserSpace userSpace = (UserSpace)getOrLoadDataSpace();
        bytes = new byte[userSpace.getLength()];
        userSpace.read(bytes, 0);
        userSpace.close();

        return bytes;
    }

    private Throwable setUserSpaceBytes(byte[] bytes) throws Throwable {

        UserSpace userSpace = (UserSpace)getOrLoadDataSpace();
        userSpace.write(bytes, 0, 0, bytes.length);
        userSpace.close();

        return null;
    }

    private int getLengthInternal(Object object) throws Exception {
        if (object instanceof DataArea) {
            return ((DataArea)object).getLength();
        } else {
            return ((UserSpace)object).getLength();
        }
    }

    private Throwable handleSaveError(String aMessage, Throwable anException) {
        ISpherePlugin.logError(aMessage, anException);
        return anException;
    }

    @Override
    public String toString() {
        StringBuilder value = new StringBuilder();
        value.append(getLibrary());
        value.append("/"); //$NON-NLS-1$
        value.append(getName());
        value.append("("); //$NON-NLS-1$
        value.append(getDataType());
        value.append(")"); //$NON-NLS-1$
        return value.toString();
    }

    private Object getOrLoadDataSpace() {
        if (dataSpaceObject == null) {
            QSYSObjectPathName path = getObjectPathName();

            if (isDataArea()) {
                String type = getDataType();
                if (CHARACTER.equals(type)) {
                    dataSpaceObject = new CharacterDataArea(as400, path.getPath());
                } else if (DECIMAL.equals(type)) {
                    dataSpaceObject = new DecimalDataArea(as400, path.getPath());
                } else if (LOGICAL.equals(type)) {
                    dataSpaceObject = new LogicalDataArea(as400, path.getPath());
                } else {
                    throw produceIllegalMethodAccessException("getOrLoadDataSpace()"); //$NON-NLS-1$
                }
            } else {
                UserSpace userSpace = new UserSpace(as400, path.getPath());
                /*
                 * Must use program calls to make the read() operation work.
                 * Without using program calls, the File Server job
                 * (QPWFSERVSO), that performs the read() operation, tries to
                 * get a *SHRUPD lock, which it cannot get due to the *EXCLRD
                 * lock set by the Data Space Editor.
                 */
                userSpace.setMustUseProgramCall(true);
                dataSpaceObject = userSpace;
            }
        }
        return dataSpaceObject;
    }

    private QSYSObjectPathName getObjectPathName() {
        return remoteObject.getObjectPathName();
    }

    protected boolean isDataArea() {
        return ISeries.DTAARA.equals(getObjectType());
    }

    private String retrieveDataSpaceType(AS400 anAS400, RemoteObject remoteObject) {
        if (isDataArea()) {
            QWCRDTAA qwcrdtaa = new QWCRDTAA();
            return qwcrdtaa.getType(anAS400, remoteObject.getLibrary(), remoteObject.getName());
        }
        // User spaces are treated like *CHAR data areas.
        return AbstractWrappedDataSpace.CHARACTER;
    }

    private String retrieveDescription(AS400 anAS400, RemoteObject remoteObject) {
        return remoteObject.getDescription();
    }

    private IllegalMethodAccessException produceIllegalMethodAccessException(String aMethodName) {
        return new IllegalMethodAccessException("Method " + aMethodName + " is not applicable for a data area of type: " + getDataType()); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
