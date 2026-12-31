/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace;

import java.math.BigDecimal;

import biz.isphere.core.dataspaceeditor.CharacterDataAreaConverter;
import biz.isphere.core.internal.RemoteObject;

/**
 * Content of a data space object (user space or data area), as the Data Space
 * Editor and its delegates use it. The content comes either from an object on
 * the IBM i or from a PC file.
 */
public interface IDataSpace {

    /**
     * Returns the object type: <code>*USRSPC</code> or <code>*DTAARA</code>.
     */
    public String getObjectType();

    /**
     * Returns the data type: <code>*CHAR</code>, <code>*DEC</code> or
     * <code>*LGL</code>. User spaces are treated like character data areas.
     */
    public String getDataType();

    /**
     * Returns the remote object, the content belongs to, for finding the
     * editors of the Data Space Editor Designer. Returns <code>null</code>, if
     * the object is unknown.
     */
    public RemoteObject getRemoteObject();

    public String getText();

    public int getLength();

    public String getLengthAsText();

    public int getTextLimit();

    public int getDecimalPositions();

    /**
     * Returns the Java name of the encoding of the text fields or
     * <code>null</code>, if it does not apply.
     */
    public String getCCSIDEncoding() throws Exception;

    /**
     * Returns the converter of the text of a character data area, as
     * {@link #getStringValue()} and {@link #setValue(String)} convert it.
     * <p>
     * User spaces are treated like character data areas by
     * {@link #getDataType()} and get the converter, too: the Data Space Editor
     * Designer converts their text fields with it.
     *
     * @return converter or <code>null</code> for a decimal or logical data area
     * @throws Exception, if the CCSID is not supported
     */
    public CharacterDataAreaConverter getCharacterDataAreaConverter() throws Exception;

    public String getStringValue();

    public Throwable setValue(String aValue);

    public BigDecimal getDecimalValue();

    public Throwable setValue(BigDecimal aValue);

    public Boolean getBooleanValue();

    public Throwable setValue(Boolean aValue);

    /**
     * Returns the content as bytes. The Data Space Editor Designer edits this
     * representation:
     * <ul>
     * <li>user space (*USRSPC) and character data area (*CHAR): the bytes of
     * the object;</li>
     * <li>decimal data area (*DEC): the digits as characters of the default
     * charset of the JVM, without decimal point, as many characters as the data
     * area has digits. A negative sign takes the place of the first digit, e.g.
     * <code>-0125</code> for -1.25 with length 5 and 2 decimal positions (see
     * {@link DesignerBytes#fromDecimal(BigDecimal, int, int)});</li>
     * <li>logical data area (*LGL): <code>1</code> or <code>0</code> (see
     * {@link DesignerBytes#fromBoolean(boolean)}).</li>
     * </ul>
     *
     * @return content as bytes
     * @throws IllegalArgumentException, if the value of a decimal data area has
     *         no such representation: a negative value, that needs all digits,
     *         e.g. -123.45 with length 5 and 2 decimal positions
     * @throws Throwable, if the content cannot be read
     */
    public byte[] getBytes() throws Throwable;

    /**
     * Sets the content from bytes in the representation of {@link #getBytes()}.
     * Unlike the <code>setValue()</code> methods, it does not return an error,
     * but throws every error as an exception.
     *
     * @param bytes - content as bytes
     * @throws Throwable, if the bytes are not valid or the content cannot be
     *         written
     */
    public void setBytes(byte[] bytes) throws Throwable;
}
