/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.hexeditor;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;

import biz.isphere.core.swt.widgets.hexeditor.internal.BinaryContent;

/**
 * Tests of the content of the hex editor without UI. The calls are those of
 * <code>HexText</code> (typing hex digits in overwrite mode) and of
 * <code>HexDataSpaceEditorDelegate.doSave()</code> (reading the whole content).
 * <p>
 * Errors found while recording the video of the PC files:
 * <ul>
 * <li>Saving failed with "newPosition > limit", when an overwrite crossed the
 * border of an earlier change in one go (into it or out of it) and went on: the
 * pending changes spanned two ranges, and <code>fillWithRange()</code> copied
 * all of them into the first range.</li>
 * <li>A single nibble typed behind an earlier change kept the other nibble of a
 * wrong byte, because <code>getFromRanges()</code> ignored the data offset of
 * the range.</li>
 * </ul>
 */
public class TestBinaryContent {

    private static final int LENGTH = 32;

    private byte[] original;
    private BinaryContent content;

    @Before
    public void setUp() {
        original = new byte[LENGTH];
        for (int i = 0; i < original.length; i++) {
            original[i] = (byte)(0xC1 + i);
        }
        content = newContent(original);
    }

    @Test
    public void testOverwriteOverlappingChangeFromLowNibble() throws Exception {

        // repro: HOME, 5 x RIGHT (low nibble of byte 2), "F5", HOME, "40404040"
        type(2, 1, "F5");
        type(0, 0, "40404040");

        assertContent(change(original, 0, 0x40, 0x40, 0x40, 0x40));
    }

    @Test
    public void testOverwriteIntoChangeOfTwoBytes() throws Exception {

        type(2, 0, "F5C4");
        type(0, 0, "40404040");

        assertContent(change(original, 0, 0x40, 0x40, 0x40, 0x40));
    }

    @Test
    public void testOverwriteBeyondEarlierChange() throws Exception {

        type(2, 0, "F5C4E6");
        type(0, 0, "40404040");
        assertContent(change(original, 0, 0x40, 0x40, 0x40, 0x40, 0xE6));

        setUp();
        type(2, 0, "F5C4");
        type(0, 0, "404040404040");
        assertContent(change(original, 0, 0x40, 0x40, 0x40, 0x40, 0x40, 0x40));
    }

    @Test
    public void testOverwriteOutOfEarlierChange() throws Exception {

        // "F5" changes only byte 2; the next overwrite starts in it and runs
        // out of it
        type(2, 0, "F5");
        type(2, 0, "40404040");

        assertContent(change(original, 2, 0x40, 0x40, 0x40, 0x40));
    }

    @Test
    public void testOverwriteFromLowNibbleWithoutOverlap() throws Exception {

        type(2, 1, "F5");

        assertContent(change(original, 2, 0xCF, 0x54));
    }

    @Test
    public void testSingleLowNibbleBehindEarlierChange() throws Exception {

        content = newContent(pattern());
        type(2, 0, "F");
        type(10, 1, "7");

        assertEquals(0xA7, readAll()[10] & 0xff);
    }

    @Test
    public void testSingleLowNibbleBehindChangeOfTwoBytes() throws Exception {

        content = newContent(pattern());
        type(2, 0, "F5C4");
        type(10, 1, "7");

        assertEquals(0xA7, readAll()[10] & 0xff);
    }

    @Test
    public void testSingleHighNibbleBehindEarlierChange() throws Exception {

        content = newContent(pattern());
        type(2, 0, "F");
        type(10, 0, "4");

        assertEquals(0x45, readAll()[10] & 0xff);
    }

    @Test
    public void testSingleNibbleInInsertedFile() throws Exception {

        byte[] fileBytes = new byte[] { 0x31, 0x32, 0x33, 0x34 };
        File file = File.createTempFile("isphere-hex", ".bin"); //$NON-NLS-1$ //$NON-NLS-2$
        try {
            OutputStream out = new FileOutputStream(file);
            try {
                out.write(fileBytes);
            } finally {
                out.close();
            }

            content = newContent(original);
            content.insert(file, 4);
            // low nibble of the third byte of the inserted file
            type(6, 1, "7");

            byte[] bytes = readAll();
            assertEquals(LENGTH + fileBytes.length, bytes.length);
            assertEquals(0x37, bytes[6] & 0xff);
            assertEquals(0x31, bytes[4] & 0xff);
            assertEquals(original[4] & 0xff, bytes[8] & 0xff);

        } finally {
            content.dispose();
            file.delete();
        }
    }

    @Test
    public void testInsertIsUnchanged() throws Exception {

        content.insert((byte)0x99, 3);

        byte[] expected = new byte[LENGTH + 1];
        System.arraycopy(original, 0, expected, 0, 3);
        expected[3] = (byte)0x99;
        System.arraycopy(original, 3, expected, 4, LENGTH - 3);
        assertContent(expected);
    }

    @Test
    public void testUndoAfterOverlappingChange() throws Exception {

        type(2, 1, "F5");
        type(0, 0, "40404040");
        readAll();

        while (content.canUndo()) {
            content.undo();
            readAll(); // every intermediate state must be readable
        }

        assertArrayEquals(original, readAll());
    }

    /**
     * Known error, not fixed here: the entry of an overwrite, that runs over an
     * earlier change, keeps only the range at its start as the overwriting
     * range (<code>BinaryContentActionHistory.newRangeToCurrentAction()</code>
     * takes <code>getRangeAt(newRangePosition)</code>), and <code>redo()</code>
     * restores only that range.
     */
    @Ignore("Known error: redo after an overwrite over an earlier change does not restore the content")
    @Test
    public void testRedoAfterOverlappingChange() throws Exception {

        type(2, 0, "F5");
        type(0, 0, "40404040");
        byte[] changed = readAll();

        while (content.canUndo()) {
            content.undo();
        }
        while (content.canRedo()) {
            content.redo();
        }

        assertArrayEquals(changed, readAll());
    }

    /**
     * Compares random sequences of typing in overwrite mode, inserting and
     * deleting with a simple model of the content (without undo and redo).
     */
    @Test
    public void testRandomSequences() throws Exception {

        Random random = new Random(4711);
        for (int sequence = 0; sequence < 2000; sequence++) {

            List<Byte> model = new ArrayList<Byte>();
            for (int i = 0; i < 16; i++) {
                model.add(Byte.valueOf((byte)random.nextInt(256)));
            }
            content = newContent(toArray(model));

            StringBuilder steps = new StringBuilder();
            int count = 1 + random.nextInt(6);
            for (int step = 0; step < count; step++) {
                int operation = random.nextInt(10);
                if (operation < 7 || model.size() < 2) {
                    long position = random.nextInt(model.size());
                    int startNibble = random.nextInt(2);
                    StringBuilder digits = new StringBuilder();
                    int length = 1 + random.nextInt(12);
                    for (int i = 0; i < length; i++) {
                        digits.append(Character.forDigit(random.nextInt(16), 16));
                    }
                    steps.append("type(").append(position).append(',').append(startNibble).append(',').append(digits).append(") "); //$NON-NLS-1$
                    type(position, startNibble, digits.toString());
                    typeInModel(model, (int)position, startNibble, digits.toString());
                } else if (operation < 9) {
                    int position = random.nextInt(model.size() + 1);
                    byte value = (byte)random.nextInt(256);
                    steps.append("insert(").append(position).append(") "); //$NON-NLS-1$
                    content.insert(value, position);
                    model.add(position, Byte.valueOf(value));
                } else {
                    int position = random.nextInt(model.size());
                    int length = 1 + random.nextInt(Math.min(3, model.size() - position));
                    steps.append("delete(").append(position).append(',').append(length).append(") "); //$NON-NLS-1$
                    content.delete(position, length);
                    for (int i = 0; i < length; i++) {
                        model.remove(position);
                    }
                }
            }

            assertArrayEquals("sequence " + sequence + ": " + steps, toArray(model), readAll()); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    private BinaryContent newContent(byte[] bytes) {
        BinaryContent newContent = new BinaryContent(bytes.clone());
        newContent.setActionsHistory();
        return newContent;
    }

    /**
     * Returns bytes, whose nibbles differ from byte to byte, so that a nibble
     * of a wrong byte shows.
     */
    private byte[] pattern() {
        byte[] bytes = new byte[LENGTH];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte)(((i % 16) << 4) | (15 - i % 16));
        }
        bytes[10] = (byte)0xA5;
        return bytes;
    }

    private byte[] change(byte[] bytes, int position, int... values) {
        byte[] changed = bytes.clone();
        for (int i = 0; i < values.length; i++) {
            changed[position + i] = (byte)values[i];
        }
        return changed;
    }

    /**
     * Types hex digits in overwrite mode like
     * <code>HexText.doModifyKeyPressed()</code>: one nibble per digit, and
     * after each digit the byte under the cursor is read for the display.
     */
    private void type(long position, int startNibble, String hexDigits) throws Exception {

        byte[] displayed = new byte[1];
        int nibble = startNibble;
        for (char digit : hexDigits.toCharArray()) {
            if (position >= content.length()) {
                return; // overwrite stops at the end of the content
            }
            content.overwrite((byte)Character.digit(digit, 16), nibble * 4, 4, position);
            content.get(ByteBuffer.wrap(displayed, 0, 1), null, position);
            if (nibble == 1) {
                position++;
            }
            nibble = 1 - nibble;
        }
    }

    private void typeInModel(List<Byte> model, int position, int startNibble, String hexDigits) {

        int nibble = startNibble;
        for (char digit : hexDigits.toCharArray()) {
            if (position >= model.size()) {
                return;
            }
            int value = model.get(position).byteValue() & 0xff;
            int digitValue = Character.digit(digit, 16);
            if (nibble == 0) {
                value = (value & 0x0f) | (digitValue << 4);
            } else {
                value = (value & 0xf0) | digitValue;
            }
            model.set(position, Byte.valueOf((byte)value));
            if (nibble == 1) {
                position++;
            }
            nibble = 1 - nibble;
        }
    }

    private byte[] toArray(List<Byte> model) {
        byte[] bytes = new byte[model.size()];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = model.get(i).byteValue();
        }
        return bytes;
    }

    private void assertContent(byte[] expected) throws Exception {
        assertEquals("length", expected.length, content.length()); //$NON-NLS-1$
        assertArrayEquals("read whole", expected, readAll()); //$NON-NLS-1$
        assertArrayEquals("read byte by byte", expected, readByteByByte()); //$NON-NLS-1$
    }

    /**
     * Reads the whole content like
     * <code>HexDataSpaceEditorDelegate.doSave()</code>.
     */
    private byte[] readAll() throws Exception {
        ByteBuffer buffer = ByteBuffer.allocate((int)content.length());
        content.get(buffer, 0);
        assertEquals("bytes read", content.length(), buffer.position()); //$NON-NLS-1$
        return buffer.array();
    }

    private byte[] readByteByByte() throws Exception {
        byte[] bytes = new byte[(int)content.length()];
        for (int i = 0; i < bytes.length; i++) {
            content.get(ByteBuffer.wrap(bytes, i, 1), null, i);
        }
        return bytes;
    }
}
