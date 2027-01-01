/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.hexeditor;

import static org.junit.Assert.assertFalse;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import biz.isphere.core.swt.widgets.hexeditor.HexText;
import biz.isphere.core.swt.widgets.hexeditor.internal.BinaryContent;

/**
 * Tests of <code>HexText</code>, when it is disposed (the editor closed).
 * <p>
 * Error found with the tests of the hex editor in insert mode: after pasting a
 * selection of more than 4 MB, that was copied in the hex editor, closing the
 * editor waited about 1.2 s and left the pasted clipboard file until the end of
 * the workbench, because <code>HexText</code> disposed the clipboard, which
 * deletes the file, before the content, which still held it open.
 * <p>
 * The test writes nothing to the system clipboard: it prepares the state, that
 * <code>BinaryContentClipboard.tryGettingFileByteArray()</code> leaves after a
 * paste.
 */
public class TestHexTextDispose {

    private Display display;
    private Shell shell;
    private File pasted;
    private File lock;

    @Before
    public void setUp() throws Exception {
        display = Display.getDefault();
        shell = new Shell(display);
    }

    @After
    public void tearDown() {
        if (!shell.isDisposed()) {
            shell.dispose();
        }
        display.dispose();
        if (pasted != null) {
            pasted.delete();
        }
        if (lock != null) {
            lock.delete();
        }
    }

    @Test
    public void testPastedClipboardFileDeletedOnDispose() throws Exception {

        HexText hexText = new HexText(shell, SWT.NONE);
        BinaryContent content = new BinaryContent(new byte[16]);
        hexText.setContentProvider(content);

        // the pasted file, its lock with one reference and the counter of the
        // clipboard, as BinaryContentClipboard leaves them after a paste
        pasted = File.createTempFile("javahexeditorPasted", ".tmp"); //$NON-NLS-1$ //$NON-NLS-2$
        FileOutputStream out = new FileOutputStream(pasted);
        try {
            out.write(new byte[] { 1, 2, 3, 4 });
        } finally {
            out.close();
        }
        String path = pasted.getAbsolutePath();
        lock = new File(path.substring(0, path.length() - "tmp".length()) + "lock"); //$NON-NLS-1$ //$NON-NLS-2$
        DataOutputStream lockOut = new DataOutputStream(new FileOutputStream(lock));
        try {
            lockOut.writeInt(1);
        } finally {
            lockOut.close();
        }
        Map<File, Integer> counter = getFilesReferencesCounter(getField(hexText, "myClipboard")); //$NON-NLS-1$
        counter.put(pasted, Integer.valueOf(1));
        overwriteFromFile(content, pasted, 2);

        shell.dispose();

        assertFalse("pasted file deleted", pasted.exists()); //$NON-NLS-1$
    }

    @SuppressWarnings("unchecked")
    private Map<File, Integer> getFilesReferencesCounter(Object clipboard) throws Exception {
        return (Map<File, Integer>)getField(clipboard, "myFilesReferencesCounter"); //$NON-NLS-1$
    }

    private Object getField(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    /**
     * Calls <code>BinaryContent.overwrite(File, long)</code>, which only
     * <code>BinaryContentClipboard</code> may call, to paste in overwrite mode.
     */
    private void overwriteFromFile(BinaryContent content, File file, long position) throws Exception {
        Method method = BinaryContent.class.getDeclaredMethod("overwrite", File.class, long.class); //$NON-NLS-1$
        method.setAccessible(true);
        method.invoke(content, file, Long.valueOf(position));
    }
}
