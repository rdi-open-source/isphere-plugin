/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspaceeditor;

/**
 * Decides, whether the text of a character data area can be edited in a text
 * field, and prepares the text for the search of the text field.
 * <p>
 * The text field of
 * {@link biz.isphere.core.dataspaceeditor.delegates.CharacterDataAreaEditorDelegate}
 * loses three characters: it ends at the first U+0000 and removes U+000A and
 * U+000D (tested 2026-12-29). Other control characters, e.g. U+0009, are kept.
 * <p>
 * The text field also needs one character per byte, because it keeps the text
 * at the length of the data area. Text with characters, that need more than one
 * byte (DBCS, UTF-8 or UTF-16), is shown in the hex editor, too.
 */
public final class CharacterDataAreaText {

    private CharacterDataAreaText() {
    }

    /**
     * Returns whether the text contains a character, that the text field cannot
     * keep, so that the content must be shown in the hex editor.
     *
     * @param text - text of the character data area, converted with its CCSID,
     *        or <code>null</code>
     * @return <code>true</code>, if the text contains U+0000, U+000A or U+000D
     */
    public static boolean needsHexEditor(String text) {

        if (text == null) {
            return false;
        }

        return text.indexOf('\u0000') >= 0 || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0;
    }

    /**
     * Returns whether the text contains a character, that the text field cannot
     * keep, or whether the text has not one character per byte, so that the
     * content must be shown in the hex editor.
     *
     * @param text - text of the character data area, converted with its CCSID,
     *        or <code>null</code>
     * @param byteLength - length of the character data area in bytes
     * @return <code>true</code>, if {@link #needsHexEditor(String)} is
     *         <code>true</code> or if the length of the text is not the number
     *         of bytes
     */
    public static boolean needsHexEditor(String text, int byteLength) {

        if (text == null) {
            return false;
        }

        return needsHexEditor(text) || text.length() != byteLength;
    }

    /**
     * Returns the text in lower case with the same length, so that the search
     * of the text field, that ignores the case, finds the position in the
     * original text. {@link String#toLowerCase()} changes the length of some
     * texts, e.g. of U+0130 "&#x130;" (tested 2026-12-30).
     * <p>
     * Every character is converted on its own with the rule of
     * {@link String#equalsIgnoreCase(String)}: the lower case of its upper
     * case. So the three forms of the Greek sigma are equal, too.
     *
     * @param text - text to convert
     * @return text in lower case with the same length
     */
    public static String toLowerCaseSameLength(String text) {

        StringBuilder lowerCase = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            lowerCase.append(Character.toLowerCase(Character.toUpperCase(text.charAt(i))));
        }

        return lowerCase.toString();
    }
}
