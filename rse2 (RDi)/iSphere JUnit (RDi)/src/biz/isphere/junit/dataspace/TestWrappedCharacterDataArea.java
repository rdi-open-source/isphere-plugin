/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.dataspace;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.ibm.as400.access.AS400;
import com.ibm.as400.access.AS400Message;
import com.ibm.as400.access.CharacterDataArea;
import com.ibm.as400.access.CommandCall;
import com.ibm.as400.access.ObjectDescription;
import com.ibm.as400.access.QSYSObjectPathName;

import biz.isphere.core.dataspace.WrappedDataSpace;
import biz.isphere.core.dataspaceeditor.CharacterDataAreaText;
import biz.isphere.core.internal.RemoteObject;

/**
 * Tests of the character data areas of the object tab against an IBM i (plan
 * A23): the decision for the hex editor on the text read from the IBM i, and
 * writing the bytes, that the hex editor saves, with a fixed length. The tests
 * need a library, whose name starts with CLAUDE (rule of the developer for
 * automated tests).
 * <p>
 * System properties: like {@link TestDataSpaceTransfer}.
 */
public class TestWrappedCharacterDataArea {

    private static final int LENGTH = 20;

    private AS400 system;
    private String library;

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
    }

    @After
    public void tearDown() {
        if (system != null) {
            system.disconnectAllServices();
        }
    }

    @Test
    public void testNulOpensHexEditorAndKeepsBytes() throws Throwable {

        String name = "TCHARNUL"; //$NON-NLS-1$
        byte[] bytes = createCharacterDataArea(name, (byte)0x00);
        try {

            WrappedDataSpace dataSpace = open(name);
            assertTrue(CharacterDataAreaText.needsHexEditor(dataSpace.getStringValue()));
            assertArrayEquals(bytes, dataSpace.getBytes());

            byte[] changed = bytes.clone();
            changed[LENGTH - 1] = (byte)0xC1;
            dataSpace.setBytes(changed);
            assertArrayEquals(changed, readBytes(name));

        } finally {
            deleteDataArea(name);
        }
    }

    @Test
    public void testLineFeedOpensHexEditor() throws Exception {

        String name = "TCHARLF"; //$NON-NLS-1$
        createCharacterDataArea(name, (byte)0x25);
        try {
            WrappedDataSpace dataSpace = open(name);
            System.out.println("A23: CCSID of the job: " + system.getJobCCSIDEncoding()); //$NON-NLS-1$
            assertTrue(CharacterDataAreaText.needsHexEditor(dataSpace.getStringValue()));
        } finally {
            deleteDataArea(name);
        }
    }

    @Test
    public void testTextStaysInTextField() throws Exception {

        String name = "TCHARTXT"; //$NON-NLS-1$
        createCharacterDataArea(name, (byte)0xC1);
        try {
            assertFalse(CharacterDataAreaText.needsHexEditor(open(name).getStringValue()));
        } finally {
            deleteDataArea(name);
        }
    }

    @Test
    public void testWrongLengthIsRefused() throws Throwable {

        String name = "TCHARLEN"; //$NON-NLS-1$
        byte[] bytes = createCharacterDataArea(name, (byte)0x00);
        try {

            WrappedDataSpace dataSpace = open(name);

            for (int length : new int[] { LENGTH - 1, LENGTH + 1 }) {
                byte[] wrong = new byte[length];
                try {
                    dataSpace.setBytes(wrong);
                    fail("Bytes of a wrong length must be refused: " + length); //$NON-NLS-1$
                } catch (IllegalArgumentException e) {
                    System.out.println("A23: length " + length + ": " + e.getMessage()); //$NON-NLS-1$ //$NON-NLS-2$
                }
                assertArrayEquals(bytes, readBytes(name));
            }

        } finally {
            deleteDataArea(name);
        }
    }

    private WrappedDataSpace open(String name) throws Exception {
        return new WrappedDataSpace(system, new RemoteObject(system, name, library, "*DTAARA", "")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Creates a character data area of 20 bytes: 'A' to 'S' in EBCDIC with a
     * control byte at offset 5.
     */
    private byte[] createCharacterDataArea(String name, byte controlByte) throws Exception {

        deleteDataArea(name);
        execute("CRTDTAARA DTAARA(" + library + "/" + name + ") TYPE(*CHAR) LEN(" + LENGTH + ") TEXT('iSphere JUnit A23')"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$

        byte[] bytes = new byte[LENGTH];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte)(0xC1 + i % 9);
        }
        bytes[5] = controlByte;

        new CharacterDataArea(system, getPath(name)).write(bytes, 0, 0, LENGTH);
        assertArrayEquals(bytes, readBytes(name));

        return bytes;
    }

    private byte[] readBytes(String name) throws Exception {
        byte[] bytes = new byte[LENGTH];
        new CharacterDataArea(system, getPath(name)).read(bytes, 0, 0, LENGTH);
        return bytes;
    }

    private void deleteDataArea(String name) throws Exception {
        if (!library.startsWith("CLAUDE")) { //$NON-NLS-1$
            throw new IllegalStateException("Refusing to delete outside of a CLAUDE library: " + library); //$NON-NLS-1$
        }
        if (new ObjectDescription(system, library, name, "DTAARA").exists()) { //$NON-NLS-1$
            execute("DLTDTAARA DTAARA(" + library + "/" + name + ")"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
    }

    private String getPath(String name) {
        return new QSYSObjectPathName(library, name, "DTAARA").getPath(); //$NON-NLS-1$
    }

    private void execute(String command) throws Exception {
        CommandCall commandCall = new CommandCall(system);
        if (!commandCall.run(command)) {
            StringBuilder messages = new StringBuilder();
            for (AS400Message message : commandCall.getMessageList()) {
                messages.append(message.getID()).append(": ").append(message.getText()).append(" "); //$NON-NLS-1$ //$NON-NLS-2$
            }
            fail(command + " failed: " + messages); //$NON-NLS-1$
        }
    }
}
