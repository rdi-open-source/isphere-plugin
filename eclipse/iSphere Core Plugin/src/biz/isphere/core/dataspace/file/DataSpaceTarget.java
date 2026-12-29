/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.file;

/**
 * Describes the target object on the IBM i, a data space file is saved to: its
 * name, after a query whether it exists and its attributes, and the values for
 * creating it, if it does not exist.
 */
public class DataSpaceTarget {

    private String connectionName;
    private String library;
    private String name;
    private String objectType;

    private boolean exists;
    private String dataAreaType;
    private int length;
    private int decimalPositions;

    private String text;
    private String extendedAttribute;
    private Integer initialValue;
    private Boolean autoExtend;

    public DataSpaceTarget(String connectionName, String library, String name, String objectType) {
        this.connectionName = connectionName;
        this.library = library;
        this.name = name;
        this.objectType = objectType;
        this.exists = false;
        this.length = -1;
        this.decimalPositions = -1;
    }

    public String getConnectionName() {
        return connectionName;
    }

    public String getLibrary() {
        return library;
    }

    public String getName() {
        return name;
    }

    public String getObjectType() {
        return objectType;
    }

    public boolean exists() {
        return exists;
    }

    public void setExists(boolean exists) {
        this.exists = exists;
    }

    public String getDataAreaType() {
        return dataAreaType;
    }

    public void setDataAreaType(String dataAreaType) {
        this.dataAreaType = dataAreaType;
    }

    /**
     * Returns the length: number of bytes of a user space or a character data
     * area, number of digits of a decimal data area.
     *
     * @return length or -1, if unknown
     */
    public int getLength() {
        return length;
    }

    public void setLength(int length) {
        this.length = length;
    }

    public int getDecimalPositions() {
        return decimalPositions;
    }

    public void setDecimalPositions(int decimalPositions) {
        this.decimalPositions = decimalPositions;
    }

    /**
     * Sets the values, that are used, when the target does not exist and is
     * created.
     *
     * @param text - text of the object or <code>null</code>
     * @param extendedAttribute - extended attribute of a user space or
     *        <code>null</code>
     * @param initialValue - initial value of a user space or <code>null</code>
     *        for x'00'
     * @param autoExtend - automatic extension of a user space or
     *        <code>null</code> for the default of the system
     */
    public void setNewObjectValues(String text, String extendedAttribute, Integer initialValue, Boolean autoExtend) {
        this.text = text;
        this.extendedAttribute = extendedAttribute;
        this.initialValue = initialValue;
        this.autoExtend = autoExtend;
    }

    public String getText() {
        return text;
    }

    public String getExtendedAttribute() {
        return extendedAttribute;
    }

    public Integer getInitialValue() {
        return initialValue;
    }

    public Boolean getAutoExtend() {
        return autoExtend;
    }

    /**
     * Returns whether two queries of the same target returned the same
     * attributes.
     *
     * @param other - other query of the target
     * @return <code>true</code>, if the attributes are equal
     */
    public boolean hasSameAttributes(DataSpaceTarget other) {

        if (exists != other.exists) {
            return false;
        }

        if (!exists) {
            return true;
        }

        if (!equals(dataAreaType, other.dataAreaType)) {
            return false;
        }

        if (DataSpaceFile.TYPE_USER_SPACE.equals(objectType)) {
            return true;
        }

        return length == other.length && decimalPositions == other.decimalPositions;
    }

    private boolean equals(String value1, String value2) {
        if (value1 == null) {
            return value2 == null;
        }
        return value1.equals(value2);
    }

    public String getQualifiedName() {
        return library + "/" + name; //$NON-NLS-1$
    }

    @Override
    public String toString() {
        return getQualifiedName() + " (" + objectType + ")"; //$NON-NLS-1$ //$NON-NLS-2$
    }
}
