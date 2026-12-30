/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.file;

import java.math.BigDecimal;
import java.util.Arrays;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.NullProgressMonitor;

import com.ibm.as400.access.AS400;
import com.ibm.as400.access.AS400PackedDecimal;
import com.ibm.as400.access.CharacterDataArea;
import com.ibm.as400.access.DecimalDataArea;
import com.ibm.as400.access.LogicalDataArea;
import com.ibm.as400.access.ObjectDescription;
import com.ibm.as400.access.QSYSObjectPathName;
import com.ibm.as400.access.UserSpace;

import biz.isphere.core.dataspace.DecimalDataAreaValue;
import biz.isphere.core.dataspaceeditor.QWCRDTAA;
import biz.isphere.core.internal.ObjectLock;
import biz.isphere.core.internal.ObjectLockManager;
import biz.isphere.core.internal.RemoteObject;

/**
 * Reads data space objects (user spaces and data areas) from the IBM i into a
 * {@link DataSpaceFile} and writes the content of a {@link DataSpaceFile} to
 * the IBM i.
 * <p>
 * All operations use the same {@link AS400} object, so that the lock, the reads
 * and the writes run in the same job. User spaces always use program calls,
 * because the file server job, that jt400 uses otherwise, cannot get its lock,
 * while the object is locked with *EXCLRD.
 * <p>
 * Values are retrieved with methods, that throw an exception on errors.
 */
public class DataSpaceTransfer {

    /** Size of the chunks, user spaces are read and written in. */
    public static final int CHUNK_SIZE = 1024 * 1024;

    private static final String AUTHORITY = "*LIBCRTAUT"; //$NON-NLS-1$

    /** jt400 writes a user space only up to this offset (exclusive). */
    private static final int MAX_WRITE_END = DataSpaceFile.MAX_USER_SPACE_LENGTH - 1;

    private AS400 system;

    public DataSpaceTransfer(AS400 system) {
        this.system = system;
    }

    /**
     * Reads a user space or a data area into a new data space file, without
     * progress monitor.
     *
     * @param library - library of the object
     * @param name - name of the object
     * @param objectType - <code>*USRSPC</code> or <code>*DTAARA</code>
     * @param ccsid - CCSID of the text fields
     * @return the data space file
     * @throws Exception
     */
    public DataSpaceFile read(String library, String name, String objectType, int ccsid) throws Exception {
        return read(library, name, objectType, ccsid, null);
    }

    /**
     * Reads a user space or a data area into a new data space file.
     *
     * @param library - library of the object
     * @param name - name of the object
     * @param objectType - <code>*USRSPC</code> or <code>*DTAARA</code>
     * @param ccsid - CCSID of the text fields
     * @param monitor - progress monitor or <code>null</code>. The method calls
     *        <code>beginTask()</code>, so pass a new monitor, e.g. a child of a
     *        <code>SubMonitor</code>.
     * @return the data space file
     * @throws Exception
     */
    public DataSpaceFile read(String library, String name, String objectType, int ccsid, IProgressMonitor monitor) throws Exception {

        monitor = getMonitor(monitor);

        DataSpaceFile dataSpaceFile = new DataSpaceFile();
        dataSpaceFile.setCcsid(ccsid);
        dataSpaceFile.setObjectLibrary(library);
        dataSpaceFile.setObjectName(name);
        dataSpaceFile.setObjectType(objectType);
        dataSpaceFile.setText(retrieveText(library, name, objectType));

        if (DataSpaceFile.TYPE_USER_SPACE.equals(objectType)) {
            readUserSpace(dataSpaceFile, monitor);
        } else {
            readDataArea(dataSpaceFile, monitor);
        }

        return dataSpaceFile;
    }

    private void readUserSpace(DataSpaceFile dataSpaceFile, IProgressMonitor monitor) throws Exception {

        UserSpace userSpace = createUserSpace(dataSpaceFile.getObjectLibrary(), dataSpaceFile.getObjectName());
        try {

            int length = userSpace.getLength();
            dataSpaceFile.setLength(length);
            dataSpaceFile.setAutoExtend(Boolean.valueOf(userSpace.isAutoExtendible()));
            dataSpaceFile.setInitialValue(Integer.valueOf(userSpace.getInitialValue() & 0xFF));
            dataSpaceFile.setExtendedAttribute(retrieveExtendedAttribute(dataSpaceFile.getObjectLibrary(), dataSpaceFile.getObjectName()));

            byte[] bytes = new byte[length];
            monitor.beginTask("", length); //$NON-NLS-1$
            int offset = 0;
            while (offset < length) {
                if (monitor.isCanceled()) {
                    throw new InterruptedException();
                }
                int count = Math.min(CHUNK_SIZE, length - offset);
                int read = userSpace.read(bytes, offset, offset, count);
                if (read <= 0) {
                    break;
                }
                offset += read;
                monitor.worked(read);
            }

            dataSpaceFile.setBytes(bytes);

        } finally {
            userSpace.close();
            monitor.done();
        }
    }

    private void readDataArea(DataSpaceFile dataSpaceFile, IProgressMonitor monitor) throws Exception {

        String library = dataSpaceFile.getObjectLibrary();
        String name = dataSpaceFile.getObjectName();
        String path = getPath(library, name, DataSpaceFile.TYPE_DATA_AREA);

        String dataAreaType = retrieveDataAreaType(library, name);
        dataSpaceFile.setDataAreaType(dataAreaType);

        monitor.beginTask("", 1); //$NON-NLS-1$
        try {

            if (DataSpaceFile.DATA_AREA_CHARACTER.equals(dataAreaType)) {
                CharacterDataArea dataArea = new CharacterDataArea(system, path);
                int length = dataArea.getLength();
                byte[] bytes = new byte[length];
                dataArea.read(bytes, 0, 0, length);
                dataSpaceFile.setLength(length);
                dataSpaceFile.setBytes(bytes);
            } else if (DataSpaceFile.DATA_AREA_DECIMAL.equals(dataAreaType)) {
                DecimalDataArea dataArea = new DecimalDataArea(system, path);
                int length = dataArea.getLength();
                int decimalPositions = dataArea.getDecimalPositions();
                BigDecimal value = dataArea.read();
                dataSpaceFile.setLength(length);
                dataSpaceFile.setDecimalPositions(decimalPositions);
                dataSpaceFile.setBytes(new AS400PackedDecimal(length, decimalPositions).toBytes(value));
            } else {
                LogicalDataArea dataArea = new LogicalDataArea(system, path);
                boolean value = dataArea.read();
                dataSpaceFile.setLength(1);
                dataSpaceFile.setBytes(new byte[] { value ? DataSpaceFile.LOGICAL_TRUE : DataSpaceFile.LOGICAL_FALSE });
            }

            monitor.worked(1);

        } finally {
            monitor.done();
        }
    }

    /**
     * Queries the target object: whether it exists and, if so, its attributes.
     *
     * @param target - target to query; its attributes are set
     * @return the target
     * @throws Exception
     */
    public DataSpaceTarget query(DataSpaceTarget target) throws Exception {

        String library = target.getLibrary();
        String name = target.getName();
        String objectType = target.getObjectType();

        ObjectDescription description = new ObjectDescription(system, library, name, objectType.substring(1));
        target.setExists(description.exists());
        if (!target.exists()) {
            return target;
        }

        if (DataSpaceFile.TYPE_USER_SPACE.equals(objectType)) {
            UserSpace userSpace = createUserSpace(library, name);
            try {
                target.setLength(userSpace.getLength());
            } finally {
                userSpace.close();
            }
            return target;
        }

        String dataAreaType = retrieveDataAreaType(library, name);
        target.setDataAreaType(dataAreaType);
        String path = getPath(library, name, objectType);
        if (DataSpaceFile.DATA_AREA_CHARACTER.equals(dataAreaType)) {
            target.setLength(new CharacterDataArea(system, path).getLength());
        } else if (DataSpaceFile.DATA_AREA_DECIMAL.equals(dataAreaType)) {
            DecimalDataArea dataArea = new DecimalDataArea(system, path);
            target.setLength(dataArea.getLength());
            target.setDecimalPositions(dataArea.getDecimalPositions());
        } else {
            target.setLength(1);
        }

        return target;
    }

    /**
     * Checks, whether the content can be written to the target. The target must
     * have been queried before.
     *
     * @param target - queried target
     * @param content - content to write
     * @throws DataSpaceTransferException, if the content cannot be written
     */
    public static void checkCompatibility(DataSpaceTarget target, DataSpaceFile content) throws DataSpaceTransferException {

        DataSpaceFileError error = content.checkContent();
        if (error != null) {
            throw new DataSpaceTransferException(error);
        }

        if (!target.getObjectType().equals(content.getObjectType())) {
            throw new DataSpaceTransferException(DataSpaceTransferException.OBJECT_TYPE_MISMATCH, target.getObjectType(), content.getObjectType());
        }

        if (!target.exists() || DataSpaceFile.TYPE_USER_SPACE.equals(target.getObjectType())) {
            return;
        }

        if (!content.getDataAreaType().equals(target.getDataAreaType())) {
            throw new DataSpaceTransferException(DataSpaceTransferException.DATA_AREA_TYPE_MISMATCH, target.getDataAreaType(),
                content.getDataAreaType());
        }

        int contentLength = content.getContentLength();
        if (DataSpaceFile.DATA_AREA_DECIMAL.equals(target.getDataAreaType())) {
            if (target.getLength() != contentLength || target.getDecimalPositions() != content.getDecimalPositions()) {
                throw new DataSpaceTransferException(DataSpaceTransferException.LENGTH_MISMATCH, target.getLength() + ", " //$NON-NLS-1$
                    + target.getDecimalPositions(), contentLength + ", " + content.getDecimalPositions()); //$NON-NLS-1$
            }
        } else if (target.getLength() != contentLength) {
            throw new DataSpaceTransferException(DataSpaceTransferException.LENGTH_MISMATCH, Integer.toString(target.getLength()),
                Integer.toString(contentLength));
        }
    }

    /**
     * Writes the content to the target. An existing target is locked with
     * *EXCLRD, checked again against the attributes of the query and replaced.
     * A missing target is created; an object, that another job created in the
     * meantime, is never replaced.
     * <p>
     * A new object gets the values of
     * {@link DataSpaceTarget#setNewObjectValues(String, String, Integer, Boolean)}.
     *
     * @param target - the queried target
     * @param content - content to write
     * @throws Exception
     */
    public void write(DataSpaceTarget target, DataSpaceFile content) throws Exception {
        write(target, content, null);
    }

    /**
     * Writes the content to the target with progress monitor.
     *
     * @param target - the queried target
     * @param content - content to write
     * @param monitor - progress monitor or <code>null</code>; can cancel only
     *        before the first write. The method calls <code>beginTask()</code>,
     *        so pass a new monitor, e.g. a child of a <code>SubMonitor</code>.
     * @throws Exception
     * @see #write(DataSpaceTarget, DataSpaceFile)
     */
    public void write(DataSpaceTarget target, DataSpaceFile content, IProgressMonitor monitor) throws Exception {

        monitor = getMonitor(monitor);

        checkCompatibility(target, content);

        if (target.exists()) {
            replace(target, content, monitor);
        } else {
            create(target, content, monitor);
        }
    }

    private void replace(DataSpaceTarget target, DataSpaceFile content, IProgressMonitor monitor) throws Exception {

        ObjectLockManager objectLockManager = new ObjectLockManager(0);
        try {

            RemoteObject remoteObject = new RemoteObject(system, target.getName(), target.getLibrary(), target.getObjectType(), null);
            ObjectLock objectLock = objectLockManager.setExclusiveAllowReadLock(remoteObject);
            if (objectLock == null) {
                throw new DataSpaceTransferException(DataSpaceTransferException.LOCK_FAILED, objectLockManager.getErrorMessage(), null);
            }

            DataSpaceTarget current = query(
                new DataSpaceTarget(target.getConnectionName(), target.getLibrary(), target.getName(), target.getObjectType()));
            if (!current.hasSameAttributes(target)) {
                throw new DataSpaceTransferException(DataSpaceTransferException.TARGET_CHANGED, target.toString(), null);
            }
            checkCompatibility(current, content);

            if (monitor.isCanceled()) {
                throw new InterruptedException();
            }

            if (DataSpaceFile.TYPE_USER_SPACE.equals(target.getObjectType())) {
                UserSpace userSpace = createUserSpace(target.getLibrary(), target.getName());
                try {
                    byte[] bytes = content.getBytes();
                    if (userSpace.getLength() != bytes.length) {
                        userSpace.setLength(bytes.length);
                    }
                    writeUserSpace(userSpace, bytes, true, monitor);
                } finally {
                    userSpace.close();
                }
            } else {
                writeDataArea(target, content, monitor);
            }

        } finally {
            objectLockManager.dispose();
        }
    }

    private void create(DataSpaceTarget target, DataSpaceFile content, IProgressMonitor monitor) throws Exception {

        if (monitor.isCanceled()) {
            throw new InterruptedException();
        }

        String text = nullToEmpty(target.getText());
        String path = getPath(target.getLibrary(), target.getName(), target.getObjectType());
        byte[] bytes = content.getBytes();

        if (DataSpaceFile.TYPE_USER_SPACE.equals(target.getObjectType())) {
            UserSpace userSpace = createUserSpace(target.getLibrary(), target.getName());
            try {
                byte initialValue = target.getInitialValue() == null ? 0 : (byte)target.getInitialValue().intValue();
                userSpace.create(bytes.length, false, nullToEmpty(target.getExtendedAttribute()), initialValue, text, AUTHORITY);
                if (target.getAutoExtend() != null) {
                    userSpace.setAutoExtendible(target.getAutoExtend().booleanValue());
                }
                writeUserSpace(userSpace, bytes, false, monitor);
            } finally {
                userSpace.close();
            }
            return;
        }

        /*
         * jt400 creates *CHAR and *LGL data areas with command CRTDTAARA
         * without doubling the apostrophes of the text, whereas user spaces are
         * created with an API (tested 2026-12-29: CPD0020 for text "Kunde's
         * Daten"). DecimalDataAreaValue doubles them itself.
         */
        String jt400Text = text.replace("'", "''"); //$NON-NLS-1$ //$NON-NLS-2$

        String dataAreaType = content.getDataAreaType();
        if (DataSpaceFile.DATA_AREA_CHARACTER.equals(dataAreaType)) {
            CharacterDataArea dataArea = new CharacterDataArea(system, path);
            dataArea.create(bytes.length, " ", jt400Text, AUTHORITY); //$NON-NLS-1$
            dataArea.write(bytes, 0, 0, bytes.length);
        } else if (DataSpaceFile.DATA_AREA_DECIMAL.equals(dataAreaType)) {
            DecimalDataAreaValue.create(system, target.getLibrary(), target.getName(), content.getLength(), content.getDecimalPositions(),
                toDecimal(content), text, AUTHORITY);
        } else {
            LogicalDataArea dataArea = new LogicalDataArea(system, path);
            dataArea.create(bytes[0] == DataSpaceFile.LOGICAL_TRUE, jt400Text, AUTHORITY);
        }
    }

    private void writeDataArea(DataSpaceTarget target, DataSpaceFile content, IProgressMonitor monitor) throws Exception {

        String path = getPath(target.getLibrary(), target.getName(), target.getObjectType());
        byte[] bytes = content.getBytes();
        String dataAreaType = content.getDataAreaType();

        monitor.beginTask("", 1); //$NON-NLS-1$
        try {
            if (DataSpaceFile.DATA_AREA_CHARACTER.equals(dataAreaType)) {
                new CharacterDataArea(system, path).write(bytes, 0, 0, bytes.length);
            } else if (DataSpaceFile.DATA_AREA_DECIMAL.equals(dataAreaType)) {
                DecimalDataAreaValue.write(system, target.getLibrary(), target.getName(), toDecimal(content));
            } else {
                new LogicalDataArea(system, path).write(bytes[0] == DataSpaceFile.LOGICAL_TRUE);
            }
            monitor.worked(1);
        } finally {
            monitor.done();
        }
    }

    /**
     * Writes the bytes to a user space, in chunks.
     * <p>
     * The IBM i rounds the length of a user space up to a multiple of 4096
     * bytes (tested 2026-12-29). When an existing user space is replaced, the
     * bytes after the content are filled with the initial value of the user
     * space, so that the result is the same as for a new user space.
     * <p>
     * jt400 does not write the last byte of a user space of maximum length:
     * <code>UserSpace.write()</code> requires
     * <code>userSpaceOffset + length &lt; 16776704</code>. That byte is
     * compared instead and an exception is thrown, if it differs.
     */
    private void writeUserSpace(UserSpace userSpace, byte[] bytes, boolean fillRest, IProgressMonitor monitor) throws Exception {

        int spaceLength = userSpace.getLength();
        int fillLength = fillRest ? Math.max(0, spaceLength - bytes.length) : 0;

        monitor.beginTask("", bytes.length + fillLength); //$NON-NLS-1$
        try {
            writeRange(userSpace, bytes, 0, bytes.length, monitor);
            if (fillLength > 0) {
                byte[] fill = new byte[Math.min(CHUNK_SIZE, fillLength)];
                Arrays.fill(fill, userSpace.getInitialValue());
                int offset = bytes.length;
                while (offset < spaceLength) {
                    int count = Math.min(fill.length, spaceLength - offset);
                    writeRange(userSpace, fill, offset, count, 0, monitor);
                    offset += count;
                }
            }
        } finally {
            monitor.done();
        }
    }

    private void writeRange(UserSpace userSpace, byte[] bytes, int spaceOffset, int length, IProgressMonitor monitor) throws Exception {
        int offset = 0;
        while (offset < length) {
            int count = Math.min(CHUNK_SIZE, length - offset);
            writeRange(userSpace, bytes, spaceOffset + offset, count, offset, monitor);
            offset += count;
        }
    }

    private void writeRange(UserSpace userSpace, byte[] bytes, int spaceOffset, int length, int bufferOffset, IProgressMonitor monitor)
        throws Exception {

        int writable = Math.min(length, MAX_WRITE_END - spaceOffset);
        if (writable > 0) {
            userSpace.write(bytes, spaceOffset, bufferOffset, writable);
        }

        if (writable < length) {
            byte[] current = new byte[length - writable];
            userSpace.read(current, spaceOffset + writable, 0, current.length);
            for (int i = 0; i < current.length; i++) {
                if (current[i] != bytes[bufferOffset + writable + i]) {
                    throw new DataSpaceTransferException(DataSpaceTransferException.LAST_BYTE_NOT_WRITABLE,
                        Integer.toString(spaceOffset + writable + i), null);
                }
            }
        }

        monitor.worked(length);
    }

    private BigDecimal toDecimal(DataSpaceFile content) {
        return (BigDecimal)new AS400PackedDecimal(content.getLength(), content.getDecimalPositions()).toObject(content.getBytes());
    }

    private UserSpace createUserSpace(String library, String name) {
        UserSpace userSpace = new UserSpace(system, getPath(library, name, DataSpaceFile.TYPE_USER_SPACE));
        userSpace.setMustUseProgramCall(true);
        return userSpace;
    }

    private String retrieveDataAreaType(String library, String name) throws DataSpaceTransferException {

        String dataAreaType = new QWCRDTAA().getType(system, library, name);
        if (DataSpaceFile.DATA_AREA_CHARACTER.equals(dataAreaType) || DataSpaceFile.DATA_AREA_DECIMAL.equals(dataAreaType)
            || DataSpaceFile.DATA_AREA_LOGICAL.equals(dataAreaType)) {
            return dataAreaType;
        }

        throw new DataSpaceTransferException(DataSpaceTransferException.UNSUPPORTED_DATA_AREA_TYPE, dataAreaType, null);
    }

    private String retrieveText(String library, String name, String objectType) throws Exception {
        ObjectDescription description = new ObjectDescription(system, library, name, objectType.substring(1));
        return trimRight(description.getValueAsString(ObjectDescription.TEXT_DESCRIPTION));
    }

    private String retrieveExtendedAttribute(String library, String name) throws Exception {
        ObjectDescription description = new ObjectDescription(system, library, name, DataSpaceFile.TYPE_USER_SPACE.substring(1));
        return trimRight(description.getValueAsString(ObjectDescription.EXTENDED_ATTRIBUTE));
    }

    private String getPath(String library, String name, String objectType) {
        return new QSYSObjectPathName(library, name, objectType.substring(1)).getPath();
    }

    private IProgressMonitor getMonitor(IProgressMonitor monitor) {
        if (monitor == null) {
            return new NullProgressMonitor();
        }
        return monitor;
    }

    private static String trimRight(String value) {
        if (value == null) {
            return null;
        }
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == ' ') {
            end--;
        }
        return value.substring(0, end);
    }

    private static String nullToEmpty(String value) {
        if (value == null) {
            return ""; //$NON-NLS-1$
        }
        return value;
    }
}
