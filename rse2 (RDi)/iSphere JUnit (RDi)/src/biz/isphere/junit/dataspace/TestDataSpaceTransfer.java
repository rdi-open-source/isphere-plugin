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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.math.BigDecimal;
import java.util.Random;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.ibm.as400.access.AS400;
import com.ibm.as400.access.AS400PackedDecimal;
import com.ibm.as400.access.CommandCall;
import com.ibm.as400.access.ObjectDescription;
import com.ibm.as400.access.QSYSObjectPathName;
import com.ibm.as400.access.UserSpace;

import biz.isphere.core.dataspace.file.DataSpaceFile;
import biz.isphere.core.dataspace.file.DataSpaceTarget;
import biz.isphere.core.dataspace.file.DataSpaceTransfer;
import biz.isphere.core.dataspace.file.DataSpaceTransferException;
import biz.isphere.core.internal.ObjectLock;
import biz.isphere.core.internal.ObjectLockManager;
import biz.isphere.core.internal.RemoteObject;

/**
 * Tests of {@link DataSpaceTransfer} against an IBM i. The tests need a
 * library, that they may fill with test objects. Its name must start with
 * CLAUDE (rule of the developer for automated tests).
 * <p>
 * System properties:
 * <ul>
 * <li>isphere.junit.as400 - host name (default: localhost, for a run on the IBM
 * i itself)</li>
 * <li>isphere.junit.username, isphere.junit.password - default: *CURRENT</li>
 * <li>isphere.junit.library - default: CLAUDEISPH</li>
 * </ul>
 */
public class TestDataSpaceTransfer {

    private static final int CCSID = 273;

    private AS400 system;
    private String library;
    private DataSpaceTransfer transfer;

    @Before
    public void setUp() throws Exception {

        String host = System.getProperty("isphere.junit.as400", "localhost"); //$NON-NLS-1$ //$NON-NLS-2$
        String user = System.getProperty("isphere.junit.username", "*CURRENT"); //$NON-NLS-1$ //$NON-NLS-2$
        String password = System.getProperty("isphere.junit.password", "*CURRENT"); //$NON-NLS-1$ //$NON-NLS-2$
        library = System.getProperty("isphere.junit.library", "CLAUDEISPH"); //$NON-NLS-1$ //$NON-NLS-2$
        if (!library.startsWith("CLAUDE")) { //$NON-NLS-1$
            fail("Test library must start with CLAUDE: " + library); //$NON-NLS-1$
        }

        system = new AS400(host, user, password);
        system.setGuiAvailable(false);
        transfer = new DataSpaceTransfer(system);
    }

    @After
    public void tearDown() {
        if (system != null) {
            system.disconnectAllServices();
        }
    }

    @Test
    public void testSystemCcsid() throws Exception {
        // A2: CCSID of the connection, as the export dialog proposes it
        System.out.println("A2: AS400.getCcsid()=" + system.getCcsid() + ", job CCSID encoding=" + system.getJobCCSIDEncoding()); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(DataSpaceFile.isValidCcsid(system.getCcsid()));
    }

    @Test
    public void testCharacterAllBytes() throws Exception {
        // A1: raw bytes x'00'-x'FF' are not converted
        byte[] bytes = new byte[256];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte)i;
        }
        assertRoundTripCharacter("TCHAR256", bytes); //$NON-NLS-1$
    }

    @Test
    public void testCharacter2000Bytes() throws Exception {
        // A1: 2000 bytes, all values
        byte[] bytes = new byte[2000];
        new Random(4711).nextBytes(bytes);
        for (int i = 0; i < 256; i++) {
            bytes[i] = (byte)i;
        }
        assertRoundTripCharacter("TCHAR2000", bytes); //$NON-NLS-1$
    }

    @Test
    public void testDecimal() throws Exception {
        // A5
        String name = "TDEC186"; //$NON-NLS-1$
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$

        DataSpaceFile content = newDataArea(DataSpaceFile.DATA_AREA_DECIMAL,
            new AS400PackedDecimal(18, 6).toBytes(new BigDecimal("-123456789012.345678"))); //$NON-NLS-1$
        content.setLength(18);
        content.setDecimalPositions(6);
        content.setText("Decimal 18,6"); //$NON-NLS-1$

        write(name, content);

        DataSpaceFile exported = transfer.read(library, name, DataSpaceFile.TYPE_DATA_AREA, CCSID);
        assertEquals(DataSpaceFile.DATA_AREA_DECIMAL, exported.getDataAreaType());
        assertEquals(18, exported.getLength());
        assertEquals(6, exported.getDecimalPositions());
        assertEquals("-123456789012.345678", exported.getDecimalValue().toPlainString()); //$NON-NLS-1$
        assertArrayEquals(content.getBytes(), exported.getBytes());
        assertEquals("Decimal 18,6", exported.getText()); //$NON-NLS-1$
        assertTrue(exported.isTypeKnown());

        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
    }

    @Test
    public void testLogical() throws Exception {
        String name = "TLGL"; //$NON-NLS-1$
        for (byte value : new byte[] { DataSpaceFile.LOGICAL_TRUE, DataSpaceFile.LOGICAL_FALSE }) {
            deleteObject(name, "*DTAARA"); //$NON-NLS-1$
            DataSpaceFile content = newDataArea(DataSpaceFile.DATA_AREA_LOGICAL, new byte[] { value });
            write(name, content);
            DataSpaceFile exported = transfer.read(library, name, DataSpaceFile.TYPE_DATA_AREA, CCSID);
            assertEquals(DataSpaceFile.DATA_AREA_LOGICAL, exported.getDataAreaType());
            assertArrayEquals(new byte[] { value }, exported.getBytes());
        }
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
    }

    @Test
    public void testUserSpaceWithAttributes() throws Exception {
        // A8: text and extended attribute
        String name = "TUSATTR"; //$NON-NLS-1$
        deleteObject(name, "*USRSPC"); //$NON-NLS-1$

        byte[] bytes = new byte[4096];
        new Random(815).nextBytes(bytes);
        DataSpaceFile content = newUserSpace(bytes);
        content.setText("User space with attributes"); //$NON-NLS-1$
        content.setExtendedAttribute("TESTATTR"); //$NON-NLS-1$
        content.setAutoExtend(Boolean.TRUE);
        content.setInitialValue(Integer.valueOf(0xFF));

        write(name, content);

        DataSpaceFile exported = transfer.read(library, name, DataSpaceFile.TYPE_USER_SPACE, CCSID);
        assertArrayEquals(bytes, exported.getBytes());
        assertEquals("User space with attributes", exported.getText()); //$NON-NLS-1$
        assertEquals("TESTATTR", exported.getExtendedAttribute()); //$NON-NLS-1$
        assertEquals(Boolean.TRUE, exported.getAutoExtend());
        assertEquals(Integer.valueOf(0xFF), exported.getInitialValue());
        assertEquals(4096, exported.getLength());

        deleteObject(name, "*USRSPC"); //$NON-NLS-1$
    }

    @Test
    public void testUserSpaceWithoutAttributes() throws Exception {
        // A8: empty text and extended attribute
        String name = "TUSNOATTR"; //$NON-NLS-1$
        deleteObject(name, "*USRSPC"); //$NON-NLS-1$

        DataSpaceFile content = newUserSpace(new byte[] { 1, 2, 3 });
        write(name, content);

        DataSpaceFile exported = transfer.read(library, name, DataSpaceFile.TYPE_USER_SPACE, CCSID);
        System.out.println("A8: text='" + exported.getText() + "', extended attribute='" + exported.getExtendedAttribute() + "', autoExtend=" //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            + exported.getAutoExtend() + ", initialValue=" + exported.getInitialValue()); //$NON-NLS-1$
        assertEquals("", exported.getText()); //$NON-NLS-1$
        assertEquals("", exported.getExtendedAttribute()); //$NON-NLS-1$
        assertUserSpaceContent(new byte[] { 1, 2, 3 }, exported.getBytes(), (byte)0);

        deleteObject(name, "*USRSPC"); //$NON-NLS-1$
    }

    @Test
    public void testReplaceUserSpaceLength() throws Exception {
        // A4, A10: replace with shorter and longer content under the own
        // *EXCLRD lock
        String name = "TUSREPL"; //$NON-NLS-1$
        deleteObject(name, "*USRSPC"); //$NON-NLS-1$

        write(name, newUserSpace(new byte[10000]));

        byte[] shorter = new byte[100];
        new Random(1).nextBytes(shorter);
        write(name, newUserSpace(shorter));
        DataSpaceFile exported = transfer.read(library, name, DataSpaceFile.TYPE_USER_SPACE, CCSID);
        System.out.println("A4: length after replace with 100 bytes: " + exported.getLength()); //$NON-NLS-1$
        assertEquals(4096, exported.getLength());
        assertUserSpaceContent(shorter, exported.getBytes(), (byte)0);

        byte[] longer = new byte[20000];
        new Random(2).nextBytes(longer);
        write(name, newUserSpace(longer));
        exported = transfer.read(library, name, DataSpaceFile.TYPE_USER_SPACE, CCSID);
        System.out.println("A4: length after replace with 20000 bytes: " + exported.getLength()); //$NON-NLS-1$
        assertEquals(20480, exported.getLength());
        assertUserSpaceContent(longer, exported.getBytes(), (byte)0);

        // the bytes after a shorter content are filled with the initial value
        byte[] filled = new byte[] { 7, 7, 7 };
        write(name, newUserSpace(filled));
        exported = transfer.read(library, name, DataSpaceFile.TYPE_USER_SPACE, CCSID);
        assertEquals(4096, exported.getLength());
        assertUserSpaceContent(filled, exported.getBytes(), (byte)0);

        deleteObject(name, "*USRSPC"); //$NON-NLS-1$
    }

    @Test
    public void testWriteUnderLockWithoutProgramCall() throws Exception {
        // A10, counter test: without program calls, the write under the own
        // *EXCLRD lock fails
        String name = "TUSNOPGM"; //$NON-NLS-1$
        deleteObject(name, "*USRSPC"); //$NON-NLS-1$
        write(name, newUserSpace(new byte[100]));

        ObjectLockManager objectLockManager = new ObjectLockManager(0);
        try {
            ObjectLock lock = objectLockManager.setExclusiveAllowReadLock(new RemoteObject(system, name, library, "*USRSPC", null)); //$NON-NLS-1$
            assertNotNull(objectLockManager.getErrorMessage(), lock);
            UserSpace userSpace = new UserSpace(system, new QSYSObjectPathName(library, name, "USRSPC").getPath()); //$NON-NLS-1$
            userSpace.setMustUseProgramCall(false);
            try {
                userSpace.write(new byte[] { 1, 2, 3 }, 0, 0, 3);
                System.out.println("A10: write without program call under *EXCLRD lock succeeded"); //$NON-NLS-1$
            } catch (Exception e) {
                System.out.println("A10: write without program call under *EXCLRD lock failed: " + e); //$NON-NLS-1$
            } finally {
                userSpace.close();
            }
        } finally {
            objectLockManager.dispose();
        }

        deleteObject(name, "*USRSPC"); //$NON-NLS-1$
    }

    @Test
    public void testMaximumUserSpace() throws Exception {
        // A9, A12: user space at the limit, written and read in chunks
        String name = "TUSMAX"; //$NON-NLS-1$
        deleteObject(name, "*USRSPC"); //$NON-NLS-1$

        byte[] bytes = new byte[DataSpaceFile.MAX_USER_SPACE_LENGTH];
        new Random(3).nextBytes(bytes);
        bytes[bytes.length - 1] = 0; // jt400 cannot write the last byte; it
                                     // must equal the initial value

        long start = System.currentTimeMillis();
        write(name, newUserSpace(bytes));
        long written = System.currentTimeMillis();
        DataSpaceFile exported = transfer.read(library, name, DataSpaceFile.TYPE_USER_SPACE, CCSID);
        long read = System.currentTimeMillis();
        System.out.println("A12: wrote " + bytes.length + " bytes in " + (written - start) + " ms, read in " + (read - written) + " ms"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertArrayEquals(bytes, exported.getBytes());

        // last byte different from the user space: refused
        bytes[bytes.length - 1] = 1;
        try {
            write(name, newUserSpace(bytes));
            fail("Last byte cannot be written."); //$NON-NLS-1$
        } catch (DataSpaceTransferException e) {
            assertEquals(DataSpaceTransferException.LAST_BYTE_NOT_WRITABLE, e.getReason());
        }

        deleteObject(name, "*USRSPC"); //$NON-NLS-1$
    }

    @Test
    public void testLimits() throws Exception {
        // A9: one above the limits
        String name = "TLIMIT"; //$NON-NLS-1$

        deleteObject(name, "*USRSPC"); //$NON-NLS-1$
        UserSpace userSpace = new UserSpace(system, new QSYSObjectPathName(library, name, "USRSPC").getPath()); //$NON-NLS-1$
        userSpace.setMustUseProgramCall(true);
        try {
            userSpace.create(DataSpaceFile.MAX_USER_SPACE_LENGTH + 1, false, "", (byte)0, "", "*LIBCRTAUT"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            System.out.println("A9: user space with " + (DataSpaceFile.MAX_USER_SPACE_LENGTH + 1) + " bytes created, length=" //$NON-NLS-1$ //$NON-NLS-2$
                + userSpace.getLength());
        } catch (Exception e) {
            System.out.println("A9: user space with " + (DataSpaceFile.MAX_USER_SPACE_LENGTH + 1) + " bytes failed: " + e); //$NON-NLS-1$ //$NON-NLS-2$
        } finally {
            userSpace.close();
        }
        deleteObject(name, "*USRSPC"); //$NON-NLS-1$

        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
        try {
            execute("CRTDTAARA DTAARA(" + library + "/" + name + ") TYPE(*CHAR) LEN(2001)"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            System.out.println("A9: *CHAR 2001 created"); //$NON-NLS-1$
        } catch (Exception e) {
            System.out.println("A9: *CHAR 2001 failed: " + e.getMessage()); //$NON-NLS-1$
        }
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
        try {
            execute("CRTDTAARA DTAARA(" + library + "/" + name + ") TYPE(*DEC) LEN(24 9)"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            System.out.println("A9: *DEC 24,9 created"); //$NON-NLS-1$
        } catch (Exception e) {
            System.out.println("A9: *DEC 24,9 failed: " + e.getMessage()); //$NON-NLS-1$
        }
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
        try {
            execute("CRTDTAARA DTAARA(" + library + "/" + name + ") TYPE(*DEC) LEN(25 9)"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            System.out.println("A9: *DEC 25,9 created"); //$NON-NLS-1$
        } catch (Exception e) {
            System.out.println("A9: *DEC 25,9 failed: " + e.getMessage()); //$NON-NLS-1$
        }
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
        try {
            execute("CRTDTAARA DTAARA(" + library + "/" + name + ") TYPE(*DEC) LEN(24 10)"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            System.out.println("A9: *DEC 24,10 created"); //$NON-NLS-1$
        } catch (Exception e) {
            System.out.println("A9: *DEC 24,10 failed: " + e.getMessage()); //$NON-NLS-1$
        }
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
    }

    @Test
    public void testReplaceDataAreaWithOtherLength() throws Exception {
        String name = "TCHARLEN"; //$NON-NLS-1$
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$

        byte[] original = new byte[] { (byte)0xC1, (byte)0xC2, (byte)0xC3, (byte)0xC4 };
        write(name, newDataArea(DataSpaceFile.DATA_AREA_CHARACTER, original));

        try {
            write(name, newDataArea(DataSpaceFile.DATA_AREA_CHARACTER, new byte[] { 1, 2, 3, 4, 5 }));
            fail("Data area with another length must not be replaced."); //$NON-NLS-1$
        } catch (DataSpaceTransferException e) {
            assertEquals(DataSpaceTransferException.LENGTH_MISMATCH, e.getReason());
        }

        assertArrayEquals(original, transfer.read(library, name, DataSpaceFile.TYPE_DATA_AREA, CCSID).getBytes());

        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
    }

    @Test
    public void testTextWithApostrophe() throws Exception {
        // A11: text with an apostrophe
        String text = "Kunde's Daten"; //$NON-NLS-1$

        String name = "TAPOSUS"; //$NON-NLS-1$
        deleteObject(name, "*USRSPC"); //$NON-NLS-1$
        DataSpaceFile userSpace = newUserSpace(new byte[] { 1 });
        userSpace.setText(text);
        assertTextAfterCreate(name, userSpace, text);
        deleteObject(name, "*USRSPC"); //$NON-NLS-1$

        name = "TAPOSCHR"; //$NON-NLS-1$
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
        DataSpaceFile character = newDataArea(DataSpaceFile.DATA_AREA_CHARACTER, new byte[] { (byte)0xC1 });
        character.setText(text);
        assertTextAfterCreate(name, character, text);
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$

        DataSpaceFile decimal = newDataArea(DataSpaceFile.DATA_AREA_DECIMAL, new AS400PackedDecimal(5, 2).toBytes(new BigDecimal("1.50"))); //$NON-NLS-1$
        decimal.setLength(5);
        decimal.setDecimalPositions(2);
        decimal.setText(text);
        assertTextAfterCreate(name, decimal, text);
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$

        DataSpaceFile logical = newDataArea(DataSpaceFile.DATA_AREA_LOGICAL, new byte[] { DataSpaceFile.LOGICAL_TRUE });
        logical.setText(text);
        assertTextAfterCreate(name, logical, text);
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
    }

    @Test
    public void testLockedBySecondJob() throws Exception {
        String name = "TUSLOCK"; //$NON-NLS-1$
        deleteObject(name, "*USRSPC"); //$NON-NLS-1$
        write(name, newUserSpace(new byte[] { 1, 2, 3 }));

        // *EXCLRD of another job, e.g. a Data Space Editor in mode EDIT
        AS400 secondJob = new AS400(system);
        try {
            CommandCall command = new CommandCall(secondJob);
            assertTrue(command.run("ALCOBJ OBJ((" + library + "/" + name + " *USRSPC *EXCLRD)) WAIT(0)")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            try {
                write(name, newUserSpace(new byte[] { 4, 5, 6 }));
                fail("Locked object must not be replaced."); //$NON-NLS-1$
            } catch (Exception e) {
                System.out.println("Lock *EXCLRD, write: " + e); //$NON-NLS-1$
            }
            try {
                DataSpaceFile exported = transfer.read(library, name, DataSpaceFile.TYPE_USER_SPACE, CCSID);
                System.out.println("Lock *EXCLRD, export: ok, " + exported.getBytes().length + " bytes, text='" + exported.getText() + "'"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            } catch (Exception e) {
                System.out.println("Lock *EXCLRD, export: " + e); //$NON-NLS-1$
            }
            UserSpace userSpace = new UserSpace(system, new QSYSObjectPathName(library, name, "USRSPC").getPath()); //$NON-NLS-1$
            userSpace.setMustUseProgramCall(true);
            try {
                byte[] buffer = new byte[3];
                userSpace.read(buffer, 0, 0, 3);
                System.out.println("Lock *EXCLRD, UserSpace.read: ok, length=" + userSpace.getLength()); //$NON-NLS-1$
            } catch (Exception e) {
                System.out.println("Lock *EXCLRD, UserSpace.read: " + e); //$NON-NLS-1$
            } finally {
                userSpace.close();
            }
        } finally {
            secondJob.disconnectAllServices();
        }

        // *EXCL of another job: the object cannot even be queried
        secondJob = new AS400(system);
        try {
            CommandCall command = new CommandCall(secondJob);
            assertTrue(command.run("ALCOBJ OBJ((" + library + "/" + name + " *USRSPC *EXCL)) WAIT(0)")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            try {
                write(name, newUserSpace(new byte[] { 4, 5, 6 }));
                fail("Locked object must not be replaced."); //$NON-NLS-1$
            } catch (Exception e) {
                System.out.println("Lock *EXCL: " + e); //$NON-NLS-1$
            }
        } finally {
            secondJob.disconnectAllServices();
        }

        assertUserSpaceContent(new byte[] { 1, 2, 3 }, transfer.read(library, name, DataSpaceFile.TYPE_USER_SPACE, CCSID).getBytes(), (byte)0);
        deleteObject(name, "*USRSPC"); //$NON-NLS-1$
    }

    @Test
    public void testTypeMismatch() throws Exception {
        String name = "TTYPE"; //$NON-NLS-1$
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
        write(name, newDataArea(DataSpaceFile.DATA_AREA_CHARACTER, new byte[] { (byte)0xC1 }));

        try {
            write(name, newDataArea(DataSpaceFile.DATA_AREA_LOGICAL, new byte[] { DataSpaceFile.LOGICAL_TRUE }));
            fail("Data area type mismatch expected."); //$NON-NLS-1$
        } catch (DataSpaceTransferException e) {
            assertEquals(DataSpaceTransferException.DATA_AREA_TYPE_MISMATCH, e.getReason());
        }

        DataSpaceTarget target = transfer.query(new DataSpaceTarget(null, library, name, DataSpaceFile.TYPE_DATA_AREA));
        try {
            DataSpaceTransfer.checkCompatibility(target, newUserSpace(new byte[] { 1 }));
            fail("Object type mismatch expected."); //$NON-NLS-1$
        } catch (DataSpaceTransferException e) {
            assertEquals(DataSpaceTransferException.OBJECT_TYPE_MISMATCH, e.getReason());
        }

        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
    }

    @Test
    public void testCreateWhenObjectAppeared() throws Exception {
        // A7: create never replaces an object, that appeared after the query
        String name = "TAPPEAR"; //$NON-NLS-1$

        deleteObject(name, "*USRSPC"); //$NON-NLS-1$
        DataSpaceTarget userSpaceTarget = transfer.query(new DataSpaceTarget(null, library, name, DataSpaceFile.TYPE_USER_SPACE));
        assertFalse(userSpaceTarget.exists());
        write(name, newUserSpace(new byte[] { 1, 2, 3 }));
        try {
            transfer.write(userSpaceTarget, newUserSpace(new byte[] { 4, 5, 6 }));
            fail("User space must not be replaced."); //$NON-NLS-1$
        } catch (Exception e) {
            System.out.println("A7: user space: " + e); //$NON-NLS-1$
        }
        assertUserSpaceContent(new byte[] { 1, 2, 3 }, transfer.read(library, name, DataSpaceFile.TYPE_USER_SPACE, CCSID).getBytes(), (byte)0);
        deleteObject(name, "*USRSPC"); //$NON-NLS-1$

        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
        DataSpaceTarget dataAreaTarget = transfer.query(new DataSpaceTarget(null, library, name, DataSpaceFile.TYPE_DATA_AREA));
        assertFalse(dataAreaTarget.exists());
        write(name, newDataArea(DataSpaceFile.DATA_AREA_CHARACTER, new byte[] { (byte)0xC1 }));
        try {
            transfer.write(dataAreaTarget, newDataArea(DataSpaceFile.DATA_AREA_CHARACTER, new byte[] { (byte)0xC2 }));
            fail("Data area must not be replaced."); //$NON-NLS-1$
        } catch (Exception e) {
            System.out.println("A7: data area: " + e); //$NON-NLS-1$
        }
        assertArrayEquals(new byte[] { (byte)0xC1 }, transfer.read(library, name, DataSpaceFile.TYPE_DATA_AREA, CCSID).getBytes());
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
    }

    private void assertTextAfterCreate(String name, DataSpaceFile content, String text) throws Exception {
        try {
            write(name, content);
            String actual = new ObjectDescription(system, library, name, content.getObjectType().substring(1))
                .getValueAsString(ObjectDescription.TEXT_DESCRIPTION);
            System.out.println("A11: " + content.getObjectType() + " " + content.getDataAreaType() + ": created, text='" + actual + "'"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            assertEquals(text, actual.trim());
        } catch (Exception e) {
            System.out.println("A11: " + content.getObjectType() + " " + content.getDataAreaType() + ": failed: " + e); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            throw e;
        }
    }

    /**
     * The IBM i rounds the length of a user space up to a multiple of 4096
     * bytes. The bytes after the content hold the initial value.
     */
    private void assertUserSpaceContent(byte[] expected, byte[] actual, byte initialValue) {
        assertEquals(0, actual.length % 4096);
        assertTrue(actual.length >= expected.length);
        for (int i = 0; i < actual.length; i++) {
            byte expectedByte = i < expected.length ? expected[i] : initialValue;
            if (actual[i] != expectedByte) {
                fail("Byte " + i + ": expected " + expectedByte + ", actual " + actual[i]); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
        }
    }

    private void assertRoundTripCharacter(String name, byte[] bytes) throws Exception {
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
        write(name, newDataArea(DataSpaceFile.DATA_AREA_CHARACTER, bytes));
        DataSpaceFile exported = transfer.read(library, name, DataSpaceFile.TYPE_DATA_AREA, CCSID);
        assertEquals(DataSpaceFile.DATA_AREA_CHARACTER, exported.getDataAreaType());
        assertArrayEquals(bytes, exported.getBytes());
        deleteObject(name, "*DTAARA"); //$NON-NLS-1$
    }

    private void write(String name, DataSpaceFile content) throws Exception {
        DataSpaceTarget target = transfer.query(new DataSpaceTarget(null, library, name, content.getObjectType()));
        target.setNewObjectValues(content.getText(), content.getExtendedAttribute(), content.getInitialValue(), content.getAutoExtend());
        transfer.write(target, content);
    }

    private DataSpaceFile newUserSpace(byte[] bytes) {
        DataSpaceFile content = new DataSpaceFile();
        content.setCcsid(CCSID);
        content.setObjectType(DataSpaceFile.TYPE_USER_SPACE);
        content.setBytes(bytes);
        return content;
    }

    private DataSpaceFile newDataArea(String dataAreaType, byte[] bytes) {
        DataSpaceFile content = new DataSpaceFile();
        content.setCcsid(CCSID);
        content.setObjectType(DataSpaceFile.TYPE_DATA_AREA);
        content.setDataAreaType(dataAreaType);
        content.setBytes(bytes);
        return content;
    }

    private void deleteObject(String name, String objectType) throws Exception {
        if (!library.startsWith("CLAUDE")) { //$NON-NLS-1$
            throw new IllegalStateException("Refusing to delete outside of a CLAUDE library: " + library); //$NON-NLS-1$
        }
        if (new ObjectDescription(system, library, name, objectType.substring(1)).exists()) {
            if ("*USRSPC".equals(objectType)) { //$NON-NLS-1$
                execute("DLTUSRSPC USRSPC(" + library + "/" + name + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            } else {
                execute("DLTDTAARA DTAARA(" + library + "/" + name + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
        }
    }

    private void execute(String command) throws Exception {
        CommandCall commandCall = new CommandCall(system);
        if (!commandCall.run(command)) {
            StringBuilder messages = new StringBuilder();
            for (int i = 0; i < commandCall.getMessageList().length; i++) {
                messages.append(commandCall.getMessageList()[i].getID()).append(": ").append(commandCall.getMessageList()[i].getText()).append(' '); //$NON-NLS-1$
            }
            throw new Exception(command + " failed: " + messages); //$NON-NLS-1$
        }
    }
}
