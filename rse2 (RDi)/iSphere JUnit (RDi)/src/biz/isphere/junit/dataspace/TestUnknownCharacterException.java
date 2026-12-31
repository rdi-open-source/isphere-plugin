/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.dataspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import biz.isphere.base.internal.ExceptionHelper;
import biz.isphere.base.internal.StringHelper;
import biz.isphere.core.dataspaceeditor.CharacterDataAreaConverter;
import biz.isphere.core.dataspaceeditordesigner.model.DDataSpaceValue;
import biz.isphere.core.internal.exception.UnknownCharacterException;

/**
 * Tests the message, that the Data Space Editor Designer shows, when a text
 * field contains a character, that the CCSID does not know: the dialog shows it
 * with {@link ExceptionHelper#getLocalizedMessage(Throwable)}. A visible
 * character is shown with its code, any other character only with its code.
 * Offline, no IBM i needed, but needs the Messages of iSphere, in any language.
 */
public class TestUnknownCharacterException {

    private static final String FIELD = "Text"; //$NON-NLS-1$

    private static final String DIVISION_SIGN = "\u00f7"; //$NON-NLS-1$

    @Test
    public void testVisibleCharacter() throws Exception {
        // Euro sign
        String message = getDialogMessage(273, "A\u20acCD"); //$NON-NLS-1$
        assertContains(message, FIELD);
        assertContains(message, "\u20ac (U+20AC)"); //$NON-NLS-1$
        assertContains(message, "273"); //$NON-NLS-1$
    }

    @Test
    public void testFormatCharacter() throws Exception {
        // right-to-left mark
        assertCodeOnly(420, "\u0628\u200f", "U+200F"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testCharacterOutsideOfBasicMultilingualPlane() throws Exception {
        // grinning face
        assertCodeOnly(273, "A\ud83d\ude00", "U+1F600"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testVariationSelector() throws Exception {
        // copyright sign, as emoji: 273 knows the copyright sign
        assertCodeOnly(273, "\u00a9\ufe0f", "U+FE0F"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testHangulFiller() throws Exception {
        assertCodeOnly(273, "A\u3164", "U+3164"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private void assertCodeOnly(int ccsid, String text, String code) throws Exception {

        String message = getDialogMessage(ccsid, text);
        assertContains(message, FIELD);
        assertContains(message, code + " "); //$NON-NLS-1$
        assertContains(message, Integer.toString(ccsid));
        assertFalse(message, message.contains(DIVISION_SIGN));
        assertFalse(message, message.contains("(U+")); //$NON-NLS-1$

        int codePoint = Integer.parseInt(code.substring(2), 16);
        assertFalse(message, message.contains(new String(Character.toChars(codePoint))));
        for (int i = 0; i < message.length(); i++) {
            char c = message.charAt(i);
            assertFalse(message, Character.isHighSurrogate(c) || Character.isLowSurrogate(c));
        }
    }

    /**
     * Saves the text into a text field, as DataSpaceEditorManager does, and
     * returns the message of the dialog.
     */
    private String getDialogMessage(int ccsid, String text) throws Exception {

        CharacterDataAreaConverter converter = new CharacterDataAreaConverter(ccsid);
        byte[] bytes = converter.toBytes(StringHelper.getFixLength("", 10)); //$NON-NLS-1$
        DDataSpaceValue value = DDataSpaceValue.getCharacterInstance(null, converter, bytes);

        try {
            value.setString(text, 0, 10);
        } catch (UnknownCharacterException e) {
            UnknownCharacterException fieldException = new UnknownCharacterException(FIELD, e);
            assertEquals(ccsid, fieldException.getCcsid());
            return ExceptionHelper.getLocalizedMessage(fieldException);
        }

        fail("UnknownCharacterException expected: " + text); //$NON-NLS-1$
        return null;
    }

    private void assertContains(String message, String text) {
        assertTrue(message, message.contains(text));
    }
}
