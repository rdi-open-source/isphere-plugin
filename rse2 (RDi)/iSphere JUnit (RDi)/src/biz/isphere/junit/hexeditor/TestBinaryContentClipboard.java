/*******************************************************************************
 * Copyright (c) 2012-2027 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.hexeditor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.swt.dnd.Clipboard;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.widgets.Display;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import biz.isphere.core.swt.widgets.hexeditor.CopyDoesNotFitException;
import biz.isphere.core.swt.widgets.hexeditor.internal.BinaryContent;
import biz.isphere.core.swt.widgets.hexeditor.internal.BinaryContentClipboard;

/**
 * Tests of <code>BinaryContentClipboard</code>, when a selection of more than 4
 * MB, that was copied in the hex editor, is pasted: the clipboard keeps it in a
 * file and counts the references to the pasted file in a lock file, also for
 * other workbenches.
 * <p>
 * Errors found with the review of the hex editor in insert mode: the first
 * paste of the clipboard file as <code>x.tmp</code> counted the references in
 * <code>x.tmp.lock</code>, but a further paste and <code>dispose()</code> in
 * <code>x.lock</code>. So the lock of the first paste stayed in the temporary
 * folder, and the pasted file was deleted, when the first workbench was closed,
 * although another workbench had pasted it, too. And the pasted file was named
 * <code>0javahexeditorPasted{0}.tmp</code>, because the number replaced
 * <code>{0}</code> as a regular expression.
 * <p>
 * Error found with the test of the hex editor in RDi 9.6: the first paste of a
 * large copy did nothing in most cases, without a message, but counted a
 * reference in the lock file. The hex editor wrote the clipboard file through a
 * memory mapped buffer, and on Windows such a file cannot be renamed to the
 * pasted file, until the buffer has been garbage collected; the result of the
 * rename was not checked. And <code>dispose()</code> left the clipboard file
 * open until the end of the workbench, when it could not empty it, because it
 * was still mapped.
 * <p>
 * Error found with the review of that fix: a copy of more than 4 MB, that is
 * smaller than the copy before, was lost without a message, because the mapped
 * clipboard file could not be truncated to its length. Since then the hex
 * editor writes the clipboard file without a mapping; the tests, that map it,
 * do so to make the rename fail.
 * <p>
 * Error found with the test of the hex editor in RDi 9.6: in overwrite mode a
 * copy, that did not fit from the caret to the end, was not pasted without a
 * message. Since then the clipboard throws a
 * <code>CopyDoesNotFitException</code>, for a small copy, a text of another
 * program, a large copy and files copied in the file explorer.
 * <p>
 * The tests write nothing to the system clipboard: a clipboard of the test
 * takes its place, and the clipboard files go into a folder of the test.
 */
public class TestBinaryContentClipboard {

    private static final int MIB = 1024 * 1024;

    private Display display;
    private String clipboardFolderPath;
    private File folder;
    private File[] systemClipboard;
    private Map<String, Object> otherClipboardData;
    private List<BinaryContent> contents;
    private RandomAccessFile holder;
    private FileLock lock;
    // keeps the buffer of mapFile() and so the mapping until the end of a test
    @SuppressWarnings("unused")
    private MappedByteBuffer mapping;

    @Before
    public void setUp() throws Exception {
        display = Display.getDefault();
        clipboardFolderPath = BinaryContentClipboard.CLIPBOARD_FOLDER_PATH;
        folder = File.createTempFile("isphere-clipboard", ""); //$NON-NLS-1$ //$NON-NLS-2$
        folder.delete();
        folder.mkdir();
        BinaryContentClipboard.CLIPBOARD_FOLDER_PATH = folder.getAbsolutePath();
        systemClipboard = new File[1];
        otherClipboardData = new HashMap<String, Object>();
        contents = new ArrayList<BinaryContent>();
    }

    @After
    public void tearDown() throws Exception {
        // the contents first: they hold the pasted files open
        for (BinaryContent content : contents) {
            content.dispose();
        }
        if (lock != null) {
            lock.release();
        }
        if (holder != null) {
            holder.close();
        }
        mapping = null;
        BinaryContentClipboard.CLIPBOARD_FOLDER_PATH = clipboardFolderPath;
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                // a mapped file can be deleted, when the buffer is collected
                BinaryContentClipboard.deleteFileALaMs(file);
            }
        }
        folder.delete();
        display.dispose();
    }

    @Test
    public void testPastedFileName() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        copyToClipboardFile();

        clipboard.getContents(content, null, 0L, true);

        assertEquals("pasted file", "javahexeditorPasted0.tmp", systemClipboard[0].getName()); //$NON-NLS-1$ //$NON-NLS-2$

        content.dispose();
        clipboard.dispose();
    }

    @Test
    public void testNoLockLeftAfterPasteAndDispose() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        copyToClipboardFile();

        clipboard.getContents(content, null, 0L, true);

        content.dispose();
        clipboard.dispose();

        assertEquals("files left", "[]", getFileNames()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testPastedFileKeptForOtherWorkbench() throws Exception {

        BinaryContentClipboard first = createClipboard();
        BinaryContent firstContent = createContent();
        BinaryContentClipboard other = createClipboard();
        BinaryContent otherContent = createContent();
        copyToClipboardFile();

        // the first paste renames the clipboard file to the pasted file and
        // puts that into the clipboard, where the other workbench finds it
        first.getContents(firstContent, null, 0L, true);
        File pasted = systemClipboard[0];
        other.getContents(otherContent, null, 0L, true);

        firstContent.dispose();
        first.dispose();

        assertTrue("lock kept", getLock(pasted).exists()); //$NON-NLS-1$
        assertTrue("pasted file kept", pasted.exists()); //$NON-NLS-1$

        otherContent.dispose();
        other.dispose();

        assertEquals("files left", "[]", getFileNames()); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testLockedPastedFileSkipped() throws Exception {

        // a pasted file, that another workbench still references
        File otherPasted = new File(folder, "javahexeditorPasted0.tmp"); //$NON-NLS-1$
        writeFile(otherPasted, new byte[] { 9, 9 });
        File otherLock = getLock(otherPasted);
        writeLock(otherLock, 1);

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        copyToClipboardFile();

        clipboard.getContents(content, null, 0L, true);

        assertEquals("pasted file", "javahexeditorPasted1.tmp", systemClipboard[0].getName()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("file of the other workbench", 2L, otherPasted.length()); //$NON-NLS-1$

        content.dispose();
        clipboard.dispose();

        assertEquals("files left", "[javahexeditorPasted0.lock, javahexeditorPasted0.tmp]", getFileNames()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("references of the other workbench", 1, readLock(otherLock)); //$NON-NLS-1$
    }

    @Test
    public void testPasteOfClipboardFileThatCannotBeRenamed() throws Exception {

        BinaryContentClipboard first = createClipboard();
        BinaryContent firstContent = createContent();
        BinaryContentClipboard other = createClipboard();
        BinaryContent otherContent = createContent();
        copyToClipboardFile();
        File clipboardFile = systemClipboard[0];
        // mapped into memory, as the hex editor wrote it, by a buffer, that has
        // not been garbage collected yet: the rename fails
        mapFile(clipboardFile);

        // overwrite mode, as in the data space editor
        long total = first.getContents(firstContent, null, 2L, false);
        File pasted = systemClipboard[0];
        other.getContents(otherContent, null, 2L, false);

        assertEquals("pasted bytes", 4L, total); //$NON-NLS-1$
        assertEquals("pasted file", "javahexeditorPasted0.tmp", pasted.getName()); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("content", "[0, 0, 1, 2, 3, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]", readContent(firstContent)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("content of the other workbench", "[0, 0, 1, 2, 3, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]", readContent(otherContent)); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("references", 2, readLock(getLock(pasted))); //$NON-NLS-1$
        if (isWindows()) {
            assertTrue("clipboard file copied", clipboardFile.exists()); //$NON-NLS-1$
        }

        firstContent.dispose();
        first.dispose();
        otherContent.dispose();
        other.dispose();

        assertFalse("pasted file deleted", pasted.exists()); //$NON-NLS-1$
        assertFalse("lock deleted", getLock(pasted).exists()); //$NON-NLS-1$
        if (isWindows()) {
            // dispose() could not empty the mapped clipboard file, but closed
            // it: it can be deleted, when the buffer has been collected
            mapping = null;
            assertTrue("clipboard file closed", BinaryContentClipboard.deleteFileALaMs(clipboardFile)); //$NON-NLS-1$
        }
    }

    @Test
    public void testInsertOfClipboardFileThatCannotBeRenamed() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        copyToClipboardFile();
        mapFile(systemClipboard[0]);

        long total = clipboard.getContents(content, null, 2L, true);

        assertEquals("inserted bytes", 4L, total); //$NON-NLS-1$
        assertEquals("content", "[0, 0, 1, 2, 3, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]", readContent(content)); //$NON-NLS-1$ //$NON-NLS-2$

        content.dispose();
        clipboard.dispose();
    }

    @Test
    public void testLargeCopyCanBeTruncatedAtOnce() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent(5 * MIB, (byte)0x11);

        clipboard.setContents(content, null, 0L, content.length());

        // a mapped file could not be truncated, until the mapped buffer has
        // been garbage collected
        File clipboardFile = systemClipboard[0];
        RandomAccessFile file = new RandomAccessFile(clipboardFile, "rw"); //$NON-NLS-1$
        try {
            file.setLength(MIB);
        } finally {
            file.close();
        }
        assertEquals("length", MIB, clipboardFile.length()); //$NON-NLS-1$

        clipboard.dispose();
    }

    @Test
    public void testSmallerLargeCopyAfterLargeCopy() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent first = createContent(6 * MIB, (byte)0x11);
        BinaryContent second = createContent(5 * MIB, (byte)0x22);
        BinaryContent target = createContent(7 * MIB, (byte)0);

        clipboard.setContents(first, null, 0L, first.length());
        clipboard.setContents(second, null, 0L, second.length());
        long total = clipboard.getContents(target, null, 0L, false);

        assertEquals("pasted bytes", 5L * MIB, total); //$NON-NLS-1$
        assertEquals("first pasted byte", 0x22, readByte(target, 0L)); //$NON-NLS-1$
        assertEquals("last pasted byte", 0x22, readByte(target, 5L * MIB - 1)); //$NON-NLS-1$
        assertEquals("byte after the paste", 0, readByte(target, 5L * MIB)); //$NON-NLS-1$

        target.dispose();
        clipboard.dispose();
    }

    @Test
    public void testPasteFailsWhenClipboardFileCanBeNeitherRenamedNorCopied() throws Exception {

        assumeTrue("file locks of Windows", isWindows()); //$NON-NLS-1$

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        copyToClipboardFile();
        File clipboardFile = systemClipboard[0];
        // open and locked, e.g. by another program
        holder = new RandomAccessFile(clipboardFile, "rw"); //$NON-NLS-1$
        lock = holder.getChannel().lock();

        try {
            clipboard.getContents(content, null, 2L, false);
            fail("IOException expected"); //$NON-NLS-1$
        } catch (IOException e) {
            // expected
        }

        assertEquals("clipboard", clipboardFile, systemClipboard[0]); //$NON-NLS-1$
        assertEquals("content", Arrays.toString(new byte[16]), readContent(content)); //$NON-NLS-1$
        assertEquals("files left", "[javahexeditorClipboard.tmp]", getFileNames()); //$NON-NLS-1$ //$NON-NLS-2$

        content.dispose();
        clipboard.dispose();
    }

    @Test
    public void testSmallCopyDoesNotFit() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        clipboard.setContents(new BinaryContent(new byte[] { 1, 2, 3, 4 }), null, 0L, 4L);

        assertDoesNotFit(clipboard, content, null, 13L, 4L, 3L);

        clipboard.dispose();
    }

    @Test
    public void testSmallCopyFitsExactly() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        clipboard.setContents(new BinaryContent(new byte[] { 1, 2, 3, 4 }), null, 0L, 4L);

        long total = clipboard.getContents(content, null, 12L, false);

        assertEquals("pasted bytes", 4L, total); //$NON-NLS-1$
        assertEquals("content", Arrays.toString(new byte[] { 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 2, 3, 4 }), readContent(content)); //$NON-NLS-1$

        clipboard.dispose();
    }

    @Test
    public void testTextDoesNotFit() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        // copied in another program
        otherClipboardData.put("TextTransfer", "ABCD"); //$NON-NLS-1$ //$NON-NLS-2$

        assertDoesNotFit(clipboard, content, "ISO-8859-1", 13L, 4L, 3L); //$NON-NLS-1$

        clipboard.dispose();
    }

    @Test
    public void testTextFitsExactly() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        otherClipboardData.put("TextTransfer", "ABCD"); //$NON-NLS-1$ //$NON-NLS-2$

        long total = clipboard.getContents(content, "ISO-8859-1", 12L, false); //$NON-NLS-1$

        assertEquals("pasted bytes", 4L, total); //$NON-NLS-1$
        assertEquals("last pasted byte", 'D', readByte(content, 15L)); //$NON-NLS-1$

        clipboard.dispose();
    }

    @Test
    public void testLargeCopyDoesNotFit() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        copyToClipboardFile();
        File clipboardFile = systemClipboard[0];

        assertDoesNotFit(clipboard, content, null, 13L, 4L, 3L);

        assertEquals("clipboard", clipboardFile, systemClipboard[0]); //$NON-NLS-1$
        assertEquals("files left", "[javahexeditorClipboard.tmp]", getFileNames()); //$NON-NLS-1$ //$NON-NLS-2$

        clipboard.dispose();
    }

    @Test
    public void testLargeCopyFitsExactly() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        copyToClipboardFile();

        long total = clipboard.getContents(content, null, 12L, false);

        assertEquals("pasted bytes", 4L, total); //$NON-NLS-1$
        assertEquals("content", Arrays.toString(new byte[] { 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 2, 3, 4 }), readContent(content)); //$NON-NLS-1$

        content.dispose();
        clipboard.dispose();
    }

    @Test
    public void testFilesDoNotFit() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        copyFilesInFileExplorer();

        assertDoesNotFit(clipboard, content, null, 12L, 5L, 4L);

        clipboard.dispose();
    }

    @Test
    public void testFilesFitExactly() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        copyFilesInFileExplorer();

        long total = clipboard.getContents(content, null, 11L, false);

        assertEquals("pasted bytes", 5L, total); //$NON-NLS-1$
        assertEquals("content", Arrays.toString(new byte[] { 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 2, 3, 4, 5 }), readContent(content)); //$NON-NLS-1$

        content.dispose();
        clipboard.dispose();
    }

    @Test
    public void testInsertHasNoLimit() throws Exception {

        BinaryContentClipboard clipboard = createClipboard();
        BinaryContent content = createContent();
        clipboard.setContents(new BinaryContent(new byte[] { 1, 2, 3, 4 }), null, 0L, 4L);

        long total = clipboard.getContents(content, null, 16L, true);

        assertEquals("pasted bytes", 4L, total); //$NON-NLS-1$
        assertEquals("length", 20L, content.length()); //$NON-NLS-1$

        clipboard.dispose();
    }

    /**
     * Pastes in overwrite mode and checks, that the copy is refused as too long
     * and that the content is unchanged.
     */
    private void assertDoesNotFit(BinaryContentClipboard clipboard, BinaryContent content, String charset, long start, long copyLength,
        long availableLength) throws Exception {

        String before = readContent(content);
        try {
            clipboard.getContents(content, charset, start, false);
            fail("CopyDoesNotFitException expected"); //$NON-NLS-1$
        } catch (CopyDoesNotFitException e) {
            assertEquals("copy length", copyLength, e.getCopyLength()); //$NON-NLS-1$
            assertEquals("available length", availableLength, e.getAvailableLength()); //$NON-NLS-1$
        }
        assertEquals("content", before, readContent(content)); //$NON-NLS-1$
    }

    /**
     * Does, what the file explorer does, when two files are copied: it puts
     * their paths into the clipboard, the hex editor pastes them one after the
     * other.
     */
    private void copyFilesInFileExplorer() throws Exception {
        File first = new File(folder, "first.bin"); //$NON-NLS-1$
        writeFile(first, new byte[] { 1, 2 });
        File second = new File(folder, "second.bin"); //$NON-NLS-1$
        writeFile(second, new byte[] { 3, 4, 5 });
        // in reverse order, as the hex editor expects them
        otherClipboardData.put("FileTransfer", new String[] { second.getAbsolutePath(), first.getAbsolutePath() }); //$NON-NLS-1$
    }

    private boolean isWindows() {
        return File.separatorChar == '\\';
    }

    /**
     * Maps the file into memory, as <code>BinaryContent.get(File, long,
     * long)</code> did, when it wrote the clipboard file, and keeps the buffer
     * until the end of the test.
     */
    private void mapFile(File file) throws Exception {
        RandomAccessFile mapped = new RandomAccessFile(file, "rw"); //$NON-NLS-1$
        try {
            mapping = mapped.getChannel().map(FileChannel.MapMode.READ_WRITE, 0L, mapped.length());
        } finally {
            mapped.close();
        }
    }

    private String readContent(BinaryContent content) throws Exception {
        byte[] bytes = new byte[(int)content.length()];
        content.get(ByteBuffer.wrap(bytes), 0L);
        return Arrays.toString(bytes);
    }

    /**
     * Creates a <code>BinaryContentClipboard</code>, that uses the clipboard of
     * the test in place of the system clipboard.
     */
    private BinaryContentClipboard createClipboard() throws Exception {
        BinaryContentClipboard clipboard = new BinaryContentClipboard(display);
        Field field = BinaryContentClipboard.class.getDeclaredField("myClipboard"); //$NON-NLS-1$
        field.setAccessible(true);
        ((Clipboard)field.get(clipboard)).dispose();
        field.set(clipboard, new TestClipboard(display, systemClipboard, otherClipboardData));
        return clipboard;
    }

    private BinaryContent createContent() {
        return createContent(16, (byte)0);
    }

    private BinaryContent createContent(int length, byte value) {
        byte[] bytes = new byte[length];
        Arrays.fill(bytes, value);
        BinaryContent content = new BinaryContent(bytes);
        contents.add(content);
        return content;
    }

    private int readByte(BinaryContent content, long position) throws Exception {
        byte[] bytes = new byte[1];
        content.get(ByteBuffer.wrap(bytes), position);
        return bytes[0] & 0xFF;
    }

    /**
     * Returns the lock file of a pasted file, as
     * <code>BinaryContentClipboard</code> names it for a further paste and for
     * <code>dispose()</code>: <code>x.tmp</code> is locked by
     * <code>x.lock</code>.
     */
    private File getLock(File pasted) {
        String path = pasted.getAbsolutePath();
        return new File(path.substring(0, path.length() - "tmp".length()) + "lock"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Does, what the hex editor does, when a selection of more than 4 MB is
     * copied: it writes the bytes to the clipboard file and puts the file into
     * the clipboard.
     */
    private void copyToClipboardFile() throws Exception {
        File clipboardFile = new File(folder, BinaryContentClipboard.CLIPBOARD_FILE_NAME);
        writeFile(clipboardFile, new byte[] { 1, 2, 3, 4 });
        systemClipboard[0] = clipboardFile;
    }

    private void writeFile(File file, byte[] bytes) throws Exception {
        FileOutputStream out = new FileOutputStream(file);
        try {
            out.write(bytes);
        } finally {
            out.close();
        }
    }

    /**
     * Writes the number of references to a pasted file into its lock file, as
     * <code>BinaryContentClipboard</code> does.
     */
    private void writeLock(File lock, int references) throws Exception {
        DataOutputStream out = new DataOutputStream(new FileOutputStream(lock));
        try {
            out.writeInt(references);
        } finally {
            out.close();
        }
    }

    private int readLock(File lock) throws Exception {
        DataInputStream in = new DataInputStream(new FileInputStream(lock));
        try {
            return in.readInt();
        } finally {
            in.close();
        }
    }

    /**
     * Returns the names of the files in the folder of the test, sorted.
     */
    private String getFileNames() {
        String[] names = folder.list();
        Arrays.sort(names);
        return Arrays.toString(names);
    }

    /**
     * Takes the place of the system clipboard: it holds the file, that the hex
     * editor put into the clipboard, for all clipboards of a test, and the
     * other data by the simple name of its transfer, e.g. a small copy of the
     * hex editor or the text of another program. Like the system clipboard, it
     * refuses an access after <code>dispose()</code> and from another thread,
     * e.g. of <code>BinaryContentClipboard.finalize()</code>, which would count
     * the references to the pasted file down once more.
     */
    private static class TestClipboard extends Clipboard {

        private File[] systemClipboard;
        private Map<String, Object> otherData;

        public TestClipboard(Display display, File[] systemClipboard, Map<String, Object> otherData) {
            super(display);
            this.systemClipboard = systemClipboard;
            this.otherData = otherData;
        }

        @Override
        protected void checkSubclass() {
        }

        @Override
        public Object getContents(Transfer transfer) {
            checkWidget();
            if (isFileTransfer(transfer)) {
                return systemClipboard[0];
            }
            return otherData.get(transfer.getClass().getSimpleName());
        }

        @Override
        public void clearContents() {
            checkWidget();
            systemClipboard[0] = null;
            otherData.clear();
        }

        @Override
        public void setContents(Object[] data, Transfer[] transfers) {
            checkWidget();
            systemClipboard[0] = null;
            otherData.clear();
            for (int i = 0; i < transfers.length; i++) {
                if (isFileTransfer(transfers[i])) {
                    systemClipboard[0] = (File)data[i];
                } else {
                    otherData.put(transfers[i].getClass().getSimpleName(), data[i]);
                }
            }
        }

        /**
         * Tells whether the transfer is the one of the clipboard file, the
         * private class
         * <code>BinaryContentClipboard.FileByteArrayTransfer</code>.
         */
        private boolean isFileTransfer(Transfer transfer) {
            return "FileByteArrayTransfer".equals(transfer.getClass().getSimpleName()); //$NON-NLS-1$
        }
    }
}
