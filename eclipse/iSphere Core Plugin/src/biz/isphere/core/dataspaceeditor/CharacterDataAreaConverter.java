/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspaceeditor;

import java.io.CharConversionException;
import java.io.UnsupportedEncodingException;
import java.util.Arrays;

import com.ibm.as400.access.AS400;
import com.ibm.as400.access.AS400BidiTransform;
import com.ibm.as400.access.CharConverter;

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

    private int ccsid;
    private int stringType;
    private CharConverter converter;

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
     * Converts text to bytes of the CCSID and puts them into a part of the
     * bytes, e.g. a field of the Data Space Editor Designer.
     *
     * @param text - text
     * @param bytes - bytes, that receive the converted text
     * @param offset - offset of the part
     * @param length - length of the part in bytes
     * @throws CharConversionException, if the text cannot be converted
     */
    public void toBytes(String text, byte[] bytes, int offset, int length) throws CharConversionException {
        converter.stringToByteArray(text, bytes, offset, length, stringType);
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
