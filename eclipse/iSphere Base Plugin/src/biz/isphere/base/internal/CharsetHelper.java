/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.base.internal;

import java.nio.charset.Charset;

/**
 * Checks names of Java character sets, without an exception for a name, that
 * the Java runtime does not know or that is illegal.
 */
public final class CharsetHelper {

    private CharsetHelper() {
    }

    /**
     * Returns whether the Java runtime supports a character set. It does not
     * support e.g. <code>COMPAT</code>, the encoding of a workspace of RDi
     * started with <code>-Dfile.encoding=COMPAT</code>, or <code>1155</code>,
     * because for some CCSIDs jt400 returns only the number (tested
     * 2026-12-29).
     *
     * @param charsetName - name of the character set
     * @return <code>true</code>, if the Java runtime supports the character
     *         set, <code>false</code> if not, if the name is illegal or if it
     *         is <code>null</code>
     */
    public static boolean isSupported(String charsetName) {

        if (charsetName == null) {
            return false;
        }

        try {
            return Charset.isSupported(charsetName);
        } catch (IllegalArgumentException e) {
            // illegal name of a character set
            return false;
        }
    }

    /**
     * Returns whether two names name the same Java character set, e.g.
     * <code>Cp273</code> and <code>IBM273</code>.
     *
     * @param charsetName1 - name of the first character set
     * @param charsetName2 - name of the second character set
     * @return <code>true</code>, if the Java runtime supports both character
     *         sets and they are the same, otherwise <code>false</code>, also if
     *         a name is illegal or <code>null</code>
     */
    public static boolean isSame(String charsetName1, String charsetName2) {

        if (!isSupported(charsetName1) || !isSupported(charsetName2)) {
            return false;
        }

        try {
            return Charset.forName(charsetName1).equals(Charset.forName(charsetName2));
        } catch (IllegalArgumentException e) {
            // e.g. a character set, that is supported, but cannot be loaded
            return false;
        }
    }
}
