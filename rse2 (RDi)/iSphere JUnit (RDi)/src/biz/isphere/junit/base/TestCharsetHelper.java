/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.base;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.ibm.as400.access.CharConverter;

import biz.isphere.base.internal.CharsetHelper;

/**
 * Tests the checks of the names of Java character sets, that the spooled files
 * and the hex editor use. Offline, no IBM i needed.
 */
public class TestCharsetHelper {

    @Test
    public void testSupported() throws Exception {
        assertTrue(CharsetHelper.isSupported("Cp437")); //$NON-NLS-1$
        assertTrue(CharsetHelper.isSupported("UTF-8")); //$NON-NLS-1$
        assertTrue(CharsetHelper.isSupported("Cp273")); //$NON-NLS-1$
        assertTrue(CharsetHelper.isSupported("IBM273")); //$NON-NLS-1$
    }

    @Test
    public void testNotSupported() throws Exception {
        assertFalse(CharsetHelper.isSupported(null));
        // illegal name
        assertFalse(CharsetHelper.isSupported("bad name!")); //$NON-NLS-1$
        // encoding of a workspace of RDi started with -Dfile.encoding=COMPAT
        assertFalse(CharsetHelper.isSupported("COMPAT")); //$NON-NLS-1$
        // jt400 returns only the number for CCSID 1155 (review A23, finding
        // 2.1)
        String encoding = new CharConverter(1155).getEncoding();
        assertFalse(encoding, CharsetHelper.isSupported(encoding));
    }

    @Test
    public void testSame() throws Exception {
        assertTrue(CharsetHelper.isSame("Cp273", "IBM273")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(CharsetHelper.isSame("Cp273", "Cp273")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(CharsetHelper.isSame("ISO8859_1", "ISO-8859-1")); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(CharsetHelper.isSame("Cp273", "Cp1141")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testNotSame() throws Exception {
        // unsupported, illegal or null: never the same, no exception
        assertFalse(CharsetHelper.isSame("COMPAT", "Cp273")); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(CharsetHelper.isSame("Cp273", "COMPAT")); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(CharsetHelper.isSame("COMPAT", "COMPAT")); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(CharsetHelper.isSame("bad name!", "Cp273")); //$NON-NLS-1$ //$NON-NLS-2$
        assertFalse(CharsetHelper.isSame(null, "Cp273")); //$NON-NLS-1$
        assertFalse(CharsetHelper.isSame("Cp273", null)); //$NON-NLS-1$
        assertFalse(CharsetHelper.isSame(null, null));
    }
}
