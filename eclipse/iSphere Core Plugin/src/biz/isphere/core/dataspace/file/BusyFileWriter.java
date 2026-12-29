/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.file;

import java.io.File;
import java.io.IOException;
import java.util.Properties;

import org.eclipse.swt.custom.BusyIndicator;
import org.eclipse.swt.widgets.Shell;

/**
 * Writes a pair of data space files in the UI thread and shows the busy cursor
 * meanwhile, as a user space can have up to 16 MB.
 */
public final class BusyFileWriter {

    private BusyFileWriter() {
    }

    /**
     * Writes the files like
     * {@link DataSpaceFile#write(File, byte[], Properties, String)}.
     *
     * @param shell - shell, that shows the busy cursor
     * @param binFile - the <code>.bin</code> file
     * @param someBytes - bytes to write
     * @param someProperties - properties to write
     * @param comment - comment of the properties file
     * @throws IOException
     */
    public static void write(Shell shell, final File binFile, final byte[] someBytes, final Properties someProperties, final String comment)
        throws IOException {

        final IOException[] error = new IOException[1];

        BusyIndicator.showWhile(shell.getDisplay(), new Runnable() {
            public void run() {
                try {
                    DataSpaceFile.write(binFile, someBytes, someProperties, comment);
                } catch (IOException e) {
                    error[0] = e;
                }
            }
        });

        if (error[0] != null) {
            throw error[0];
        }
    }
}
