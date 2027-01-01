/*******************************************************************************
 * Copyright (c) 2012-2027 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.hexeditor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.eclipse.swt.dnd.Clipboard;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.widgets.Display;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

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
 * The tests write nothing to the system clipboard: a clipboard of the test
 * takes its place, and the clipboard files go into a folder of the test.
 */
public class TestBinaryContentClipboard {

    private Display display;
    private String clipboardFolderPath;
    private File folder;
    private File[] systemClipboard;
    private List<BinaryContent> contents;

    @Before
    public void setUp() throws Exception {
        display = Display.getDefault();
        clipboardFolderPath = BinaryContentClipboard.CLIPBOARD_FOLDER_PATH;
        folder = File.createTempFile("isphere-clipboard", ""); //$NON-NLS-1$ //$NON-NLS-2$
        folder.delete();
        folder.mkdir();
        BinaryContentClipboard.CLIPBOARD_FOLDER_PATH = folder.getAbsolutePath();
        systemClipboard = new File[1];
        contents = new ArrayList<BinaryContent>();
    }

    @After
    public void tearDown() {
        // the contents first: they hold the pasted files open
        for (BinaryContent content : contents) {
            content.dispose();
        }
        BinaryContentClipboard.CLIPBOARD_FOLDER_PATH = clipboardFolderPath;
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                file.delete();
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

    /**
     * Creates a <code>BinaryContentClipboard</code>, that uses the clipboard of
     * the test in place of the system clipboard.
     */
    private BinaryContentClipboard createClipboard() throws Exception {
        BinaryContentClipboard clipboard = new BinaryContentClipboard(display);
        Field field = BinaryContentClipboard.class.getDeclaredField("myClipboard"); //$NON-NLS-1$
        field.setAccessible(true);
        ((Clipboard)field.get(clipboard)).dispose();
        field.set(clipboard, new TestClipboard(display, systemClipboard));
        return clipboard;
    }

    private BinaryContent createContent() {
        BinaryContent content = new BinaryContent(new byte[16]);
        contents.add(content);
        return content;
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
     * editor put into the clipboard, for all clipboards of a test. Like the
     * system clipboard, it refuses an access after <code>dispose()</code> and
     * from another thread, e.g. of
     * <code>BinaryContentClipboard.finalize()</code>, which would count the
     * references to the pasted file down once more.
     */
    private static class TestClipboard extends Clipboard {

        private File[] systemClipboard;

        public TestClipboard(Display display, File[] systemClipboard) {
            super(display);
            this.systemClipboard = systemClipboard;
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
            return null;
        }

        @Override
        public void setContents(Object[] data, Transfer[] transfers) {
            checkWidget();
            for (int i = 0; i < transfers.length; i++) {
                if (isFileTransfer(transfers[i])) {
                    systemClipboard[0] = (File)data[i];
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
