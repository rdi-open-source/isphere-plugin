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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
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
 * Errors of undo and redo (Ctrl+Z, Ctrl+Y):
 * <ul>
 * <li>Redo after an overwrite, that crossed the border of an earlier change in
 * one go, restored only the first part: the history committed the pending
 * changes, when the overwritten bytes came from another range, and kept only
 * the range at the start of the action as overwriting range.</li>
 * <li>Typing at the end of a pasted block in one go became part of the paste,
 * because a block overwrite did not end its action; undo then failed with a
 * <code>NullPointerException</code>.</li>
 * <li>A lower nibble typed after undo (or after copying a large selection) at
 * the byte, whose upper nibble was typed last, was not recorded; undo then
 * failed with a <code>NullPointerException</code>.</li>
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
     * The entry of an overwrite, that runs over an earlier change, must hold
     * the whole overwritten section as overwriting range, so that redo restores
     * all of it.
     */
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

    @Test
    public void testUndoRedoSingleOverwrite() throws Exception {

        List<byte[]> states = record();
        type(0, 0, "40404040");
        record(states);

        assertUndoAllRedoAll(states);
    }

    @Test
    public void testUndoRedoSeveralOverwrites() throws Exception {

        List<byte[]> states = record();
        type(2, 0, "F5");
        record(states);
        type(8, 1, "4040");
        record(states);
        type(20, 0, "E6");
        record(states);

        assertUndoAllRedoAll(states);
    }

    @Test
    public void testUndoRedoOverwriteIntoEarlierChange() throws Exception {

        // repro of the save error: "F5" from the low nibble of byte 2, then
        // "40404040" from byte 0
        List<byte[]> states = record();
        type(2, 1, "F5");
        record(states);
        type(0, 0, "40404040");
        record(states);

        assertUndoAllRedoAll(states);
    }

    @Test
    public void testUndoRedoOverwriteOutOfEarlierChange() throws Exception {

        List<byte[]> states = record();
        type(2, 0, "F5");
        record(states);
        type(2, 0, "40404040");
        record(states);

        assertUndoAllRedoAll(states);
    }

    @Test
    public void testUndoRedoOverwriteOverSeveralChanges() throws Exception {

        List<byte[]> states = record();
        type(2, 0, "F5");
        record(states);
        type(5, 1, "C4E");
        record(states);
        content.overwrite(ByteBuffer.wrap(new byte[] { 0x01, 0x02 }), 9);
        record(states);
        type(0, 0, "404040404040404040404040");
        record(states);

        assertUndoAllRedoAll(states);
    }

    @Test
    public void testUndoRedoCharactersOverEarlierChange() throws Exception {

        // typing in the text area: one byte per key
        List<byte[]> states = record();
        typeCharacters(3, (byte)0xF1, (byte)0xF2);
        record(states);
        typeCharacters(1, (byte)0x81, (byte)0x82, (byte)0x83, (byte)0x84, (byte)0x85);
        record(states);

        assertUndoAllRedoAll(states);
    }

    @Test
    public void testUndoRedoTypingAfterPaste() throws Exception {

        // pasting in overwrite mode overwrites a block; typing at its end
        // must not become part of the paste
        List<byte[]> states = record();
        type(1, 0, "F5");
        record(states);
        content.overwrite(ByteBuffer.wrap(new byte[] { 0x01, 0x02 }), 4);
        record(states);
        type(6, 0, "4040");
        record(states);

        assertUndoAllRedoAll(states);
    }

    @Test
    public void testUndoLowNibbleAfterRedo() throws Exception {

        // "F5A" leaves the cursor at the low nibble of byte 3
        type(2, 0, "F5A");
        content.undo();
        content.redo();
        byte[] redone = readAll();

        type(3, 1, "7");
        assertEquals(0xA7, readAll()[3] & 0xff);

        content.undo();
        assertArrayEquals(redone, readChecked());
        content.undo();
        assertArrayEquals(original, readChecked());
    }

    @Test
    public void testUndoLowNibbleAfterCopyToFile() throws Exception {

        // copying a large selection to the clipboard reads the content into a
        // file, which ends the current action
        type(2, 0, "F5A");
        byte[] typed = readAll();
        File file = File.createTempFile("isphere-hex", ".bin"); //$NON-NLS-1$ //$NON-NLS-2$
        try {
            content.get(file, 0, 8);
        } finally {
            deleteMappedFile(file);
        }

        type(3, 1, "7");

        content.undo();
        assertArrayEquals(typed, readChecked());
        content.undo();
        assertArrayEquals(original, readChecked());
    }

    @Test
    public void testUndoRedoInsert() throws Exception {

        List<byte[]> states = record();
        insertHex(3, "F5C4");
        record(states);
        insertHex(10, "E6");
        record(states);

        assertUndoAllRedoAll(states);
    }

    @Test
    public void testUndoRedoDelete() throws Exception {

        List<byte[]> states = record();
        content.delete(3, 1); // Del
        content.delete(3, 1);
        record(states);
        content.delete(9, 1); // Backspace
        content.delete(8, 1);
        record(states);
        content.delete(15, 4); // block
        record(states);

        assertUndoAllRedoAll(states);
    }

    /**
     * Known error, not fixed here, as the hex editor of iSphere has no insert
     * mode and thus deletes nothing: <code>BinaryContentActionHistory</code>
     * merges the lost ranges of a delete, when they come from the same buffer,
     * also if their data are not next to each other. After deleting 4 bytes
     * from position 6, deleting 4 bytes from position 5 loses the bytes 5 and
     * 10-12 of the original, but undo inserts the bytes 5-8.
     */
    @Ignore("Known error: undo after a delete, whose bytes come from parts of one buffer, that are not next to each other, inserts wrong bytes")
    @Test
    public void testUndoDeleteOverEarlierDelete() throws Exception {

        List<byte[]> states = record();
        content.delete(6, 4);
        record(states);
        content.delete(5, 4);
        record(states);

        assertUndoAllRedoAll(states);
    }

    /**
     * Compares random sequences of overwrites (typing hex digits, typing
     * characters, pasting a block), mixed with undo and redo, with the states
     * recorded after each overwrite. Undo must go back to a recorded state,
     * redo must return to the state before the undo. At the end, undo all must
     * restore the original and redo all the last state.
     */
    @Test
    public void testRandomUndoRedo() throws Exception {

        Random random = new Random(4711);
        for (int sequence = 0; sequence < 5000; sequence++) {

            byte[] bytes = new byte[16];
            random.nextBytes(bytes);
            content = newContent(bytes);

            StringBuilder steps = new StringBuilder();
            String message = "sequence " + sequence + ": "; //$NON-NLS-1$ //$NON-NLS-2$
            List<byte[]> timeline = record();
            int index = 0;
            List<byte[]> redoStates = new ArrayList<byte[]>();

            int count = 2 + random.nextInt(10);
            for (int step = 0; step < count; step++) {
                int kind = random.nextInt(10);
                if (kind < 3 && content.canUndo()) {
                    steps.append("undo "); //$NON-NLS-1$
                    redoStates.add(readAll());
                    content.undo();
                    index = indexBefore(timeline, index, readChecked());
                    assertTrue(message + steps, index >= 0);
                } else if (kind < 5 && content.canRedo()) {
                    steps.append("redo "); //$NON-NLS-1$
                    content.redo();
                    byte[] state = readChecked();
                    assertArrayEquals(message + steps, redoStates.remove(redoStates.size() - 1), state);
                    index = indexAfter(timeline, index, state);
                    assertTrue(message + steps, index >= 0);
                } else {
                    overwriteRandomly(random, steps);
                    while (timeline.size() > index + 1) {
                        timeline.remove(timeline.size() - 1);
                    }
                    redoStates.clear();
                    record(timeline);
                    index = timeline.size() - 1;
                    assertFalse(message + steps, content.canRedo());
                }
            }

            assertUndoAllRedoAll(message + steps, timeline.subList(0, index + 1));
        }
    }

    private void overwriteRandomly(Random random, StringBuilder steps) throws Exception {

        int position = random.nextInt((int)content.length());
        int operation = random.nextInt(3);
        if (operation == 0) {
            int startNibble = random.nextInt(2);
            StringBuilder digits = new StringBuilder();
            int length = 1 + random.nextInt(12);
            for (int i = 0; i < length; i++) {
                digits.append(Character.forDigit(random.nextInt(16), 16));
            }
            steps.append("type(").append(position).append(',').append(startNibble).append(',').append(digits).append(") "); //$NON-NLS-1$
            type(position, startNibble, digits.toString());
        } else {
            byte[] bytes = new byte[1 + random.nextInt(6)];
            random.nextBytes(bytes);
            if (operation == 1) {
                steps.append("typeCharacters(").append(position).append(',').append(bytes.length).append(") "); //$NON-NLS-1$
                typeCharacters(position, bytes);
            } else {
                // like HexText.replace() in overwrite mode
                steps.append("paste(").append(position).append(',').append(bytes.length).append(") "); //$NON-NLS-1$
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                buffer.limit((int)Math.min(buffer.limit(), content.length() - position));
                content.overwrite(buffer, position);
            }
        }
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

    /**
     * Types characters in overwrite mode like
     * <code>HexText.doModifyKeyPressed()</code> in the text area: one byte per
     * key.
     */
    private void typeCharacters(long position, byte... bytes) throws Exception {

        byte[] displayed = new byte[1];
        for (byte value : bytes) {
            if (position >= content.length()) {
                return;
            }
            content.overwrite(value, position);
            content.get(ByteBuffer.wrap(displayed, 0, 1), null, position);
            position++;
        }
    }

    /**
     * Types hex digits in insert mode like
     * <code>HexText.doModifyKeyPressed()</code>: the high nibble inserts a
     * byte, the low nibble overwrites it.
     */
    private void insertHex(long position, String hexDigits) throws Exception {

        int nibble = 0;
        for (char digit : hexDigits.toCharArray()) {
            int value = Character.digit(digit, 16);
            if (nibble == 0) {
                content.insert((byte)(value << 4), position);
            } else {
                content.overwrite((byte)value, 4, 4, position);
                position++;
            }
            nibble = 1 - nibble;
        }
    }

    /**
     * Deletes a file, that <code>BinaryContent.get(File, ...)</code> wrote
     * through a mapped buffer. On Windows the file cannot be deleted, until the
     * buffer has been garbage collected.
     */
    private void deleteMappedFile(File file) throws InterruptedException {
        for (int i = 0; i < 10 && !file.delete(); i++) {
            System.gc();
            Thread.sleep(10);
        }
    }

    private List<byte[]> record() throws Exception {
        return record(new ArrayList<byte[]>());
    }

    private List<byte[]> record(List<byte[]> states) throws Exception {
        states.add(readChecked());
        return states;
    }

    private void assertUndoAllRedoAll(List<byte[]> states) throws Exception {
        assertUndoAllRedoAll("", states); //$NON-NLS-1$
    }

    /**
     * Undoes all and redoes all. After each undo the content must be one of the
     * recorded states, going back, and in the end the first one; an action can
     * span several recorded states. Redo must show the same states in reverse
     * order and end with the state before the first undo.
     * <p>
     * The keys of one recorded step must come without a pause of more than 1.5
     * s (<code>BinaryContentActionHistory.MERGE_TIME</code>), as such a pause
     * splits them into two actions, and undo would show a state between them,
     * that was not recorded.
     */
    private void assertUndoAllRedoAll(String message, List<byte[]> states) throws Exception {

        boolean couldRedo = content.canRedo();
        byte[] last = readChecked();
        assertArrayEquals(message + "last state", states.get(states.size() - 1), last); //$NON-NLS-1$

        List<byte[]> undone = new ArrayList<byte[]>();
        int index = states.size() - 1;
        while (content.canUndo()) {
            content.undo();
            byte[] state = readChecked();
            index = indexBefore(states, index, state);
            assertTrue(message + "undo " + (undone.size() + 1) + " to a recorded state", index >= 0); //$NON-NLS-1$ //$NON-NLS-2$
            undone.add(state);
        }
        assertArrayEquals(message + "undo all", states.get(0), readChecked()); //$NON-NLS-1$

        for (int i = undone.size() - 2; i >= -1; i--) {
            assertTrue(message + "can redo", content.canRedo()); //$NON-NLS-1$
            content.redo();
            byte[] expected = i >= 0 ? undone.get(i) : last;
            assertArrayEquals(message + "redo " + (undone.size() - 1 - i), expected, readChecked()); //$NON-NLS-1$
        }
        assertEquals(message + "can redo after redo all", couldRedo, content.canRedo()); //$NON-NLS-1$
    }

    /**
     * Returns the index of the last state before index, that equals the given
     * state, or -1. An edit can leave the content unchanged, so equal states
     * are possible.
     */
    private int indexBefore(List<byte[]> states, int index, byte[] state) {
        for (int i = index - 1; i >= 0; i--) {
            if (Arrays.equals(states.get(i), state)) {
                return i;
            }
        }
        return -1;
    }

    private int indexAfter(List<byte[]> states, int index, byte[] state) {
        for (int i = index + 1; i < states.size(); i++) {
            if (Arrays.equals(states.get(i), state)) {
                return i;
            }
        }
        return -1;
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

    /**
     * Reads the content whole and byte by byte (like the display) and checks,
     * that both are equal.
     */
    private byte[] readChecked() throws Exception {
        byte[] bytes = readAll();
        assertArrayEquals("read byte by byte", bytes, readByteByByte()); //$NON-NLS-1$
        return bytes;
    }
}
