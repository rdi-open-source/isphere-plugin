/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace;

import java.math.BigDecimal;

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

    public String getStringValue();

    public Throwable setValue(String aValue);

    public BigDecimal getDecimalValue();

    public Throwable setValue(BigDecimal aValue);

    public Boolean getBooleanValue();

    public Throwable setValue(Boolean aValue);

    public byte[] getBytes() throws Throwable;

    public void setBytes(byte[] bytes) throws Throwable;
}
