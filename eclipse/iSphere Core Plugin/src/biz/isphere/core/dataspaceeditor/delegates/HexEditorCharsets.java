/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspaceeditor.delegates;

import java.nio.charset.Charset;
import java.util.Properties;

/**
 * Finds the entry of the list of character sets of the hex editor
 * (<code>ccsid.properties</code>: Java encoding = description), that matches
 * the encoding of a data space.
 */
public final class HexEditorCharsets {

    private HexEditorCharsets() {
    }

    /**
     * Returns the description of the encoding in the list, e.g. for
     * <code>ISO8859_1</code> or <code>Cp1141</code>.
     *
     * @param charsets - list of character sets
     * @param encoding - Java encoding of the data space
     * @return description or <code>null</code>, if the list has no entry for
     *         the encoding
     */
    public static String findDescription(Properties charsets, String encoding) {

        if (encoding == null) {
            return null;
        }

        return charsets.getProperty(encoding);
    }

    /**
     * Returns whether the Java runtime supports the encoding, so that the hex
     * editor can use it. For some CCSIDs jt400 returns only the number, e.g.
     * <code>1155</code>, which the Java runtime does not know (tested
     * 2026-12-29).
     *
     * @param encoding - Java encoding of the data space
     * @return <code>true</code>, if the hex editor can use the encoding
     */
    public static boolean isSupported(String encoding) {

        if (encoding == null) {
            return false;
        }

        try {
            return Charset.isSupported(encoding);
        } catch (IllegalArgumentException e) {
            // illegal name of a character set
            return false;
        }
    }
}
