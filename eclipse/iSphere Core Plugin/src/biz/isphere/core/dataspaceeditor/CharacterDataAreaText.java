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
 * field.
 * <p>
 * The text field of
 * {@link biz.isphere.core.dataspaceeditor.delegates.CharacterDataAreaEditorDelegate}
 * loses three characters: it ends at the first U+0000 and removes U+000A and
 * U+000D (tested 2026-12-29). Other control characters, e.g. U+0009, are kept.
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
}
