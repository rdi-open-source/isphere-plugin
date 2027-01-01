/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.internal.exception;

import java.io.CharConversionException;
import java.text.MessageFormat;

import biz.isphere.core.Messages;

/**
 * Thrown, when a text contains a character, that the CCSID does not know, e.g.
 * the Euro sign in CCSID 273. jt400 would convert it without an error to the
 * substitution character x'3F' or to another character.
 * <p>
 * The message shows the character and its code. It shows only the code of a
 * character, that a dialog or the status line cannot show, see
 * {@link #isShownAsCode(int)}. The message without a field is the message of
 * the status line of the editor of a character data area, the message with a
 * field the message of the Data Space Editor Designer.
 * <p>
 * {@link #getMessage()} returns the English message. Only
 * {@link #getLocalizedMessage()} uses {@link Messages}, so that the exception
 * can be created without OSGi, e.g. in a test.
 */
public class UnknownCharacterException extends CharConversionException {

    private static final long serialVersionUID = 7525015700713866587L;

    private static final String TEXT = "Character {0} (U+{1}) is not available in CCSID {2}."; //$NON-NLS-1$

    private static final String TEXT_CODE = "Character U+{0} is not available in CCSID {1}."; //$NON-NLS-1$

    private static final String TEXT_FIELD = "Field {0}: character {1} (U+{2}) is not available in CCSID {3}. Nothing has been saved."; //$NON-NLS-1$

    private static final String TEXT_FIELD_CODE = "Field {0}: character U+{1} is not available in CCSID {2}. Nothing has been saved."; //$NON-NLS-1$

    private final String fieldLabel;
    private final int codePoint;
    private final int ccsid;

    /**
     * Creates the exception for a character, that the CCSID does not know.
     *
     * @param codePoint - code point of the character
     * @param ccsid - CCSID, that does not know the character
     */
    public UnknownCharacterException(int codePoint, int ccsid) {
        this(null, codePoint, ccsid);
    }

    /**
     * Creates the exception for the field of the Data Space Editor Designer,
     * that contains the character.
     *
     * @param fieldLabel - label of the field
     * @param cause - exception, that tells the character and the CCSID
     */
    public UnknownCharacterException(String fieldLabel, UnknownCharacterException cause) {
        this(fieldLabel, cause.getCodePoint(), cause.getCcsid());
        initCause(cause);
    }

    private UnknownCharacterException(String fieldLabel, int codePoint, int ccsid) {
        this.fieldLabel = fieldLabel;
        this.codePoint = codePoint;
        this.ccsid = ccsid;
    }

    /**
     * Returns the label of the field, that contains the character.
     *
     * @return label of the field or <code>null</code>, if no field is known
     */
    public String getFieldLabel() {
        return fieldLabel;
    }

    /**
     * Returns the character, that the CCSID does not know.
     *
     * @return code point of the character
     */
    public int getCodePoint() {
        return codePoint;
    }

    /**
     * Returns the CCSID, that does not know the character.
     *
     * @return CCSID
     */
    public int getCcsid() {
        return ccsid;
    }

    /**
     * Returns the English message.
     */
    @Override
    public String getMessage() {

        if (fieldLabel == null) {
            if (isShownAsCode(codePoint)) {
                return MessageFormat.format(TEXT_CODE, getHexCodePoint(), getCcsidText());
            } else {
                return MessageFormat.format(TEXT, getCharacter(), getHexCodePoint(), getCcsidText());
            }
        } else if (isShownAsCode(codePoint)) {
            return MessageFormat.format(TEXT_FIELD_CODE, fieldLabel, getHexCodePoint(), getCcsidText());
        } else {
            return MessageFormat.format(TEXT_FIELD, fieldLabel, getCharacter(), getHexCodePoint(), getCcsidText());
        }
    }

    /**
     * Returns the message in the language of the user.
     */
    @Override
    public String getLocalizedMessage() {

        if (fieldLabel == null) {
            if (isShownAsCode(codePoint)) {
                return Messages.bind(Messages.DataSpaceEditor_Character_code_not_available_A_B, new Object[] { getHexCodePoint(), getCcsidText() });
            } else {
                return Messages.bind(Messages.DataSpaceEditor_Character_not_available_A_B_C,
                    new Object[] { getCharacter(), getHexCodePoint(), getCcsidText() });
            }
        } else if (isShownAsCode(codePoint)) {
            return Messages.bind(Messages.DataSpaceEditor_Field_A_character_code_not_available_B_C,
                new Object[] { fieldLabel, getHexCodePoint(), getCcsidText() });
        } else {
            return Messages.bind(Messages.DataSpaceEditor_Field_A_character_not_available_B_C_D,
                new Object[] { fieldLabel, getCharacter(), getHexCodePoint(), getCcsidText() });
        }
    }

    /**
     * Returns the name of the class and the English message, without
     * {@link Messages}.
     */
    @Override
    public String toString() {
        return getClass().getName() + ": " + getMessage(); //$NON-NLS-1$
    }

    private String getCharacter() {
        return new String(Character.toChars(codePoint));
    }

    private String getHexCodePoint() {
        return String.format("%04X", Integer.valueOf(codePoint)); //$NON-NLS-1$
    }

    private String getCcsidText() {
        return Integer.toString(ccsid);
    }

    /**
     * Returns whether a message shows only the code of the character, because a
     * dialog or the status line cannot show the character:
     * <ul>
     * <li>a character outside of the Basic Multilingual Plane, whose surrogate
     * pair {@link biz.isphere.base.internal.ExceptionHelper} splits under Java
     * 8,</li>
     * <li>a character of category C (control, format, private use, surrogate,
     * unassigned), that {@link biz.isphere.base.internal.ExceptionHelper}
     * replaces with a division sign,</li>
     * <li>a character of category Z (separator) or M (mark, e.g. a variation
     * selector), that a dialog does not show or puts on the blank before it,
     * </li>
     * <li>a Hangul filler, that does not draw anything.</li>
     * </ul>
     * Tested 2026-12-31 with SWT of RDi 9.6. The editors use the same rule for
     * their messages about a character, e.g. a character, that needs more than
     * one byte.
     *
     * @param codePoint - code point of the character
     * @return <code>true</code>, if the message shows only the code
     */
    public static boolean isShownAsCode(int codePoint) {

        if (codePoint >= Character.MIN_SUPPLEMENTARY_CODE_POINT) {
            return true;
        }

        switch (Character.getType(codePoint)) {
        case Character.CONTROL:
        case Character.FORMAT:
        case Character.PRIVATE_USE:
        case Character.SURROGATE:
        case Character.UNASSIGNED:
        case Character.SPACE_SEPARATOR:
        case Character.LINE_SEPARATOR:
        case Character.PARAGRAPH_SEPARATOR:
        case Character.NON_SPACING_MARK:
        case Character.ENCLOSING_MARK:
        case Character.COMBINING_SPACING_MARK:
            return true;
        default:
            return isHangulFiller(codePoint);
        }
    }

    private static boolean isHangulFiller(int codePoint) {
        return codePoint == 0x115F || codePoint == 0x1160 || codePoint == 0x3164 || codePoint == 0xFFA0;
    }
}
