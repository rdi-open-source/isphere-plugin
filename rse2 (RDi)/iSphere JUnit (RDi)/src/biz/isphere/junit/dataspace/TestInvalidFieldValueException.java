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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.math.BigDecimal;
import java.text.MessageFormat;
import java.util.Properties;

import org.junit.Test;

import biz.isphere.base.internal.ExceptionHelper;
import biz.isphere.core.internal.exception.InvalidFieldValueException;
import biz.isphere.core.internal.exception.TextDoesNotFitException;

/**
 * Tests the messages, that the Data Space Editor Designer shows, when it cannot
 * save the value of a field: they name the field and the input or the value.
 * Offline, no IBM i needed. The English messages do not need the Messages of
 * iSphere, the German texts are read from their properties file.
 */
public class TestInvalidFieldValueException {

    private static final String FIELD = "Amount"; //$NON-NLS-1$

    @Test
    public void testNotANumber() {

        NumberFormatException cause = new NumberFormatException("Infinite or NaN"); //$NON-NLS-1$
        InvalidFieldValueException exception = InvalidFieldValueException.notANumber(FIELD, "1.2.3", cause); //$NON-NLS-1$
        assertEquals(FIELD, exception.getFieldLabel());
        assertSame(cause, exception.getCause());
        assertEquals("Field Amount: '1.2.3' is not a number. Nothing has been saved.", exception.getMessage()); //$NON-NLS-1$
        assertEquals(InvalidFieldValueException.class.getName() + ": " + exception.getMessage(), exception.toString()); //$NON-NLS-1$

        // empty input
        assertEquals("Field Amount: '' is not a number. Nothing has been saved.", InvalidFieldValueException.notANumber(FIELD, "", cause) //$NON-NLS-1$ //$NON-NLS-2$
            .getMessage());

        assertGerman("Feld Amount: '1.2.3' ist keine Zahl. Es wurde nichts gespeichert.", "DataSpaceEditor_Field_A_not_a_number_B", FIELD, "1.2.3"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testNotAWholeNumber() {

        InvalidFieldValueException exception = InvalidFieldValueException.notAWholeNumber(FIELD, "200", Byte.MIN_VALUE, Byte.MAX_VALUE, null); //$NON-NLS-1$
        assertEquals("Field Amount: '200' is not a whole number from -128 to 127. Nothing has been saved.", exception.getMessage()); //$NON-NLS-1$

        // no thousands separator
        exception = InvalidFieldValueException.notAWholeNumber(FIELD, "x", Long.MIN_VALUE, Long.MAX_VALUE, new NumberFormatException()); //$NON-NLS-1$
        assertEquals("Field Amount: 'x' is not a whole number from -9223372036854775808 to 9223372036854775807. Nothing has been saved.", //$NON-NLS-1$
            exception.getMessage());

        assertGerman("Feld Amount: 'x' ist keine ganze Zahl von -128 bis 127. Es wurde nichts gespeichert.", //$NON-NLS-1$
            "DataSpaceEditor_Field_A_not_a_whole_number_B_C_D", FIELD, "x", "-128", "127"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    @Test
    public void testValueDoesNotFit() {

        InvalidFieldValueException exception = InvalidFieldValueException.valueDoesNotFit(FIELD, new BigDecimal("12345"), 5, 2, null); //$NON-NLS-1$
        assertEquals("Field Amount: the value 12345 does not fit into 5 digits with 2 decimal positions. Nothing has been saved.", //$NON-NLS-1$
            exception.getMessage());

        // plain value, no exponent
        exception = InvalidFieldValueException.valueDoesNotFit(FIELD, new BigDecimal("-1.2E+3"), 5, 2, null); //$NON-NLS-1$
        assertEquals("Field Amount: the value -1200 does not fit into 5 digits with 2 decimal positions. Nothing has been saved.", //$NON-NLS-1$
            exception.getMessage());

        assertGerman("Feld Amount: Der Wert -1200 passt nicht in 5 Stellen mit 2 Dezimalstellen. Es wurde nichts gespeichert.", //$NON-NLS-1$
            "DataSpaceEditor_Field_A_value_B_does_not_fit_C_D", FIELD, "-1200", "5", "2"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    @Test
    public void testTextTooLong() {

        TextDoesNotFitException cause = new TextDoesNotFitException(12, 10, 1200);
        InvalidFieldValueException exception = InvalidFieldValueException.textDoesNotFit(FIELD, cause);
        assertSame(cause, exception.getCause());
        assertEquals("Field Amount: the value needs 12 bytes and does not fit into the 10 bytes of the field. Nothing has been saved.", //$NON-NLS-1$
            exception.getMessage());

        assertGerman("Feld Amount: Der Wert braucht 12 Bytes und passt nicht in die 10 Bytes des Felds. Es wurde nichts gespeichert.", //$NON-NLS-1$
            "DataSpaceEditor_Field_A_needs_B_bytes_C", FIELD, "12", "10"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testRestNotFillable() {

        InvalidFieldValueException exception = InvalidFieldValueException.textDoesNotFit(FIELD, new TextDoesNotFitException(4, 5, 1200));
        assertEquals("Field Amount: the remaining 1 bytes of the field cannot be filled with blanks of CCSID 1200. Nothing has been saved.", //$NON-NLS-1$
            exception.getMessage());

        assertGerman(
            "Feld Amount: Die restlichen 1 Bytes des Felds lassen sich nicht mit Leerzeichen des CCSID 1200 f\u00fcllen. Es wurde nichts gespeichert.", //$NON-NLS-1$
            "DataSpaceEditor_Field_A_cannot_fill_B_bytes_C", FIELD, "1", "1200"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testLocalizedMessages() {

        // in the language of the user, as the dialog of the editor shows it
        assertLocalized(InvalidFieldValueException.notANumber(FIELD, "1,2,3", null), "'1,2,3'"); //$NON-NLS-1$ //$NON-NLS-2$
        assertLocalized(InvalidFieldValueException.notAWholeNumber(FIELD, "200", -128, 127, null), "'200'", "-128", "127"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertLocalized(InvalidFieldValueException.valueDoesNotFit(FIELD, new BigDecimal("12345"), 5, 2, null), "12345", "5", "2"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertLocalized(InvalidFieldValueException.textDoesNotFit(FIELD, new TextDoesNotFitException(12, 10, 1200)), "12", "10"); //$NON-NLS-1$ //$NON-NLS-2$
        assertLocalized(InvalidFieldValueException.textDoesNotFit(FIELD, new TextDoesNotFitException(4, 5, 1200)), "1", "1200"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private void assertLocalized(InvalidFieldValueException exception, String... values) {

        String message = ExceptionHelper.getLocalizedMessage(exception);
        assertTrue(message, message.contains(FIELD));
        for (String value : values) {
            assertTrue(message + " / " + value, message.contains(value)); //$NON-NLS-1$
        }
        assertFalse(message, message.contains("{")); //$NON-NLS-1$
        assertFalse(message, message.contains("''")); //$NON-NLS-1$
        assertFalse(message, message.startsWith("NLS missing")); //$NON-NLS-1$
    }

    /**
     * Checks the German text of a message with the arguments, that the
     * exception passes. {@link MessageFormat} formats these texts with string
     * arguments as NLS.bind does: <code>''</code> becomes <code>'</code>.
     */
    private void assertGerman(String expected, String key, Object... arguments) {

        String text = loadGermanTexts().getProperty(key);
        assertNotNull(key, text);
        assertEquals(expected, MessageFormat.format(text, arguments));
    }

    private Properties loadGermanTexts() {

        Properties texts = new Properties();
        try {
            InputStream in = InvalidFieldValueException.class.getResourceAsStream("/biz/isphere/core/messages_de.properties"); //$NON-NLS-1$
            assertNotNull(in);
            try {
                texts.load(in);
            } finally {
                in.close();
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        return texts;
    }
}
