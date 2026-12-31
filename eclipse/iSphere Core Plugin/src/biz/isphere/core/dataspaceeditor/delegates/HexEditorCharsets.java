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
     * <code>ISO8859_1</code> or <code>Cp1141</code>. Finds also another name of
     * the same Java character set, e.g. <code>IBM01141</code>, that jt400 of
     * RDi 9.9 (JTOpen 21.0.7) returns instead of <code>Cp1141</code>.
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

        String description = charsets.getProperty(encoding);
        if (description != null) {
            return description;
        }

        return findDescriptionOfSameCharset(charsets, encoding);
    }

    /**
     * Returns the description of the entry, whose key names the same Java
     * character set as the encoding. Keys, that the Java runtime does not know,
     * are skipped.
     */
    private static String findDescriptionOfSameCharset(Properties charsets, String encoding) {

        if (!isSupported(encoding)) {
            return null;
        }

        Charset charset = Charset.forName(encoding);
        for (Object key : charsets.keySet()) {
            String name = (String)key;
            if (isSupported(name) && charset.equals(Charset.forName(name))) {
                return charsets.getProperty(name);
            }
        }

        return null;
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
