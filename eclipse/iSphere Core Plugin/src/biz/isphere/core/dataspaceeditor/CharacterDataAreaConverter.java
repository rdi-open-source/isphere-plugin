/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspaceeditor;

import java.io.UnsupportedEncodingException;
import java.util.Arrays;

import com.ibm.as400.access.AS400;
import com.ibm.as400.access.AS400BidiTransform;
import com.ibm.as400.access.CharConverter;

import biz.isphere.core.internal.exception.TextDoesNotFitException;

/**
 * Converts the text of a character data area, as jt400 converts it for a data
 * area of the IBM i: with the string type of a bidi CCSID, e.g. 420 or 424, so
 * that the text of a PC file has the same order and shape as the text of the
 * object (tested 2026-12-30).
 * <p>
 * A character is known to the CCSID, if it comes back unchanged after the
 * conversion to bytes and back to text. jt400 converts other characters without
 * an error to the substitution character x'3F' or to another character, e.g. a
 * full width digit to a digit in CCSID 1141 (tested 2026-12-30).
 */
public class CharacterDataAreaConverter {

    private static final String BLANK = " "; //$NON-NLS-1$

    private static final String IDEOGRAPHIC_SPACE = "\u3000"; //$NON-NLS-1$

    private int ccsid;
    private int stringType;
    private CharConverter converter;

    private boolean isBlankKnown;
    private String blankCharacter;
    private byte[] blankBytes;

    /**
     * Creates a converter without a connection to an IBM i, e.g. for a PC file.
     *
     * @param ccsid - CCSID of the text
     * @throws UnsupportedEncodingException, if the CCSID is not supported
     */
    public CharacterDataAreaConverter(int ccsid) throws UnsupportedEncodingException {
        this(ccsid, new CharConverter(ccsid));
    }

    /**
     * Creates a converter for a data area of the IBM i.
     *
     * @param ccsid - CCSID of the text, the CCSID of the job
     * @param system - system of the data area
     * @throws UnsupportedEncodingException, if the CCSID is not supported
     */
    public CharacterDataAreaConverter(int ccsid, AS400 system) throws UnsupportedEncodingException {
        this(ccsid, new CharConverter(ccsid, system));
    }

    private CharacterDataAreaConverter(int ccsid, CharConverter converter) {
        this.ccsid = ccsid;
        this.converter = converter;
        if (AS400BidiTransform.isBidiCcsid(ccsid)) {
            // same string type as jt400 DataAreaImplRemote.retrieve() and
            // write(), including the cast to char
            this.stringType = AS400BidiTransform.getStringType((char)ccsid);
        } else {
            this.stringType = 0;
        }
    }

    /**
     * Returns the CCSID of the text.
     *
     * @return CCSID
     */
    public int getCcsid() {
        return ccsid;
    }

    /**
     * Converts bytes of the CCSID to text.
     *
     * @param bytes - bytes of the CCSID
     * @return text
     */
    public String toText(byte[] bytes) {
        return toText(bytes, 0, bytes.length);
    }

    /**
     * Converts a part of the bytes of the CCSID to text, e.g. a field of the
     * Data Space Editor Designer.
     *
     * @param bytes - bytes of the CCSID
     * @param offset - offset of the part
     * @param length - length of the part in bytes
     * @return text
     */
    public String toText(byte[] bytes, int offset, int length) {
        return converter.byteArrayToString(bytes, offset, length, stringType);
    }

    /**
     * Converts text to bytes of the CCSID.
     *
     * @param text - text
     * @return bytes of the CCSID
     */
    public byte[] toBytes(String text) {
        return converter.stringToByteArray(text, stringType);
    }

    /**
     * Converts text to the bytes of a field, e.g. a field of the Data Space
     * Editor Designer: the converted text, filled up with blanks of the CCSID
     * to exactly <code>length</code> bytes. The length is counted in bytes, so
     * that a text of a mixed, DBCS or Unicode CCSID fits as long as its bytes
     * fit, e.g. SO, two DBCS characters, SI and a letter in 7 bytes of CCSID
     * 5035, filled up with three SBCS blanks.
     * <p>
     * The blank is U+0020, if the CCSID knows it, otherwise U+3000, e.g.
     * x'4040' of the pure DBCS CCSIDs 300, 835 or 4396. A CCSID without a
     * blank, e.g. 953, cannot fill up the bytes (tested 2026-12-31 with jt400
     * 8.5.6130).
     *
     * @param text - text
     * @param length - length of the field in bytes
     * @return bytes of the field
     * @throws TextDoesNotFitException, if the converted text needs more than
     *         <code>length</code> bytes, or if the remaining bytes cannot be
     *         filled with whole blanks, e.g. an odd number of bytes with the
     *         blank x'0020' of CCSID 1200
     */
    public byte[] toBytes(String text, int length) throws TextDoesNotFitException {

        byte[] textBytes = toBytes(text);
        if (textBytes.length > length) {
            throw new TextDoesNotFitException(textBytes.length, length, ccsid);
        }

        byte[] fieldBytes = new byte[length];
        System.arraycopy(textBytes, 0, fieldBytes, 0, textBytes.length);
        if (textBytes.length == length) {
            return fieldBytes;
        }

        byte[] blank = getBlankBytes();
        if (blank == null || (length - textBytes.length) % blank.length != 0) {
            throw new TextDoesNotFitException(textBytes.length, length, ccsid);
        }

        for (int i = textBytes.length; i < length; i += blank.length) {
            System.arraycopy(blank, 0, fieldBytes, i, blank.length);
        }

        return fieldBytes;
    }

    /**
     * Returns the blank, that {@link #toBytes(String, int)} fills up a field
     * with: U+0020, if the CCSID knows it, otherwise U+3000.
     *
     * @return blank or <code>null</code>, if the CCSID knows neither U+0020 nor
     *         U+3000
     */
    public String getBlankCharacter() {

        if (!isBlankKnown) {
            if (isKnown(BLANK.codePointAt(0))) {
                blankCharacter = BLANK;
            } else if (isKnown(IDEOGRAPHIC_SPACE.codePointAt(0))) {
                blankCharacter = IDEOGRAPHIC_SPACE;
            } else {
                blankCharacter = null;
            }
            if (blankCharacter != null) {
                blankBytes = toBytes(blankCharacter);
            }
            isBlankKnown = true;
        }

        return blankCharacter;
    }

    private byte[] getBlankBytes() {
        getBlankCharacter();
        return blankBytes;
    }

    /**
     * Returns the index of the first character, that the CCSID does not know:
     * that does not come back unchanged after the conversion to bytes and back
     * to text. A character outside of the Basic Multilingual Plane is checked
     * as one character, not as two halves of a surrogate pair.
     *
     * @param text - text to check
     * @return <code>char</code> index of the first unknown character or -1, if
     *         the CCSID knows all characters
     */
    public int indexOfUnknownCharacter(String text) {

        int index = 0;
        while (index < text.length()) {
            int codePoint = text.codePointAt(index);
            if (!isKnown(codePoint)) {
                return index;
            }
            index += Character.charCount(codePoint);
        }

        return -1;
    }

    /**
     * Returns the index of the first character, that needs more than one byte
     * per <code>char</code>, e.g. a DBCS character of a mixed CCSID, that needs
     * SO, two bytes and SI, or an umlaut in UTF-8. Each character is converted
     * on its own. A character, that cannot be converted, e.g. a single half of
     * a surrogate pair in CCSID 1208, counts as a character, that needs more
     * than one byte.
     *
     * @param text - text to check
     * @return <code>char</code> index of the first character, that needs more
     *         than one byte per <code>char</code>, or -1, if there is none
     */
    public int indexOfMultiByteCharacter(String text) {

        int index = 0;
        while (index < text.length()) {
            int codePoint = text.codePointAt(index);
            int charCount = Character.charCount(codePoint);
            if (getByteCount(codePoint) > charCount) {
                return index;
            }
            index += charCount;
        }

        return -1;
    }

    /**
     * Returns the number of bytes, that a character needs, when it is converted
     * on its own, e.g. 4 bytes for a DBCS character of a mixed CCSID: SO, two
     * bytes and SI.
     *
     * @param codePoint - code point of the character
     * @return number of bytes or {@link Integer#MAX_VALUE}, if the character
     *         cannot be converted
     */
    public int getByteCount(int codePoint) {

        try {
            return toBytes(new String(Character.toChars(codePoint))).length;
        } catch (RuntimeException e) {
            // e.g. a single half of a surrogate pair in CCSID 1208
            return Integer.MAX_VALUE;
        }
    }

    /**
     * Returns whether the text gives exactly the bytes. It does not, if the
     * bytes contain a byte, that the CCSID does not define, or if the text
     * contains a character, that the CCSID does not know.
     *
     * @param text - text, e.g. converted from the bytes
     * @param bytes - bytes of the CCSID
     * @return <code>true</code>, if the text gives the same bytes
     */
    public boolean isRoundTripExact(String text, byte[] bytes) {
        return Arrays.equals(toBytes(text), bytes);
    }

    private boolean isKnown(int codePoint) {

        String character = new String(Character.toChars(codePoint));

        try {
            return character.equals(toText(toBytes(character)));
        } catch (RuntimeException e) {
            // e.g. a single half of a surrogate pair in CCSID 1208 (tested
            // 2026-12-30: ArrayIndexOutOfBoundsException)
            return false;
        }
    }
}
