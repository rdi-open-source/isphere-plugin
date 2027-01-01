/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.internal.exception;

import java.math.BigDecimal;
import java.text.MessageFormat;

import biz.isphere.core.Messages;

/**
 * Thrown, when the Data Space Editor Designer cannot save the value of a field,
 * that the user changed: the input is not a number, the value does not fit into
 * the field or the text needs more bytes than the field has. The message names
 * the field and the input or the value, and that nothing has been saved.
 * <p>
 * {@link #getMessage()} returns the English message. Only
 * {@link #getLocalizedMessage()} uses {@link Messages}, so that the exception
 * can be created without OSGi, e.g. in a test.
 */
public class InvalidFieldValueException extends Exception {

    private static final long serialVersionUID = 4906153744185320419L;

    private static final int NOT_A_NUMBER = 1;
    private static final int NOT_A_WHOLE_NUMBER = 2;
    private static final int VALUE_DOES_NOT_FIT = 3;
    private static final int TEXT_TOO_LONG = 4;
    private static final int REST_NOT_FILLABLE = 5;

    private static final String TEXT_NOT_A_NUMBER = "Field {0}: ''{1}'' is not a number. Nothing has been saved."; //$NON-NLS-1$

    private static final String TEXT_NOT_A_WHOLE_NUMBER = "Field {0}: ''{1}'' is not a whole number from {2} to {3}. Nothing has been saved."; //$NON-NLS-1$

    private static final String TEXT_VALUE_DOES_NOT_FIT = "Field {0}: the value {1} does not fit into {2} digits with {3} decimal positions. Nothing has been saved."; //$NON-NLS-1$

    private static final String TEXT_TEXT_TOO_LONG = "Field {0}: the value needs {1} bytes and does not fit into the {2} bytes of the field. Nothing has been saved."; //$NON-NLS-1$

    private static final String TEXT_REST_NOT_FILLABLE = "Field {0}: the remaining {1} bytes of the field cannot be filled with blanks of CCSID {2}. Nothing has been saved."; //$NON-NLS-1$

    private final int kind;
    private final String fieldLabel;
    private final String[] values;

    private InvalidFieldValueException(int kind, String fieldLabel, String[] values, Throwable cause) {
        this.kind = kind;
        this.fieldLabel = fieldLabel;
        this.values = values;
        if (cause != null) {
            initCause(cause);
        }
    }

    /**
     * Creates the exception for the input of a decimal field, that is not a
     * number.
     *
     * @param fieldLabel - label of the field
     * @param input - input as the user typed it
     * @param cause - exception of the conversion
     * @return exception
     */
    public static InvalidFieldValueException notANumber(String fieldLabel, String input, Throwable cause) {
        return new InvalidFieldValueException(NOT_A_NUMBER, fieldLabel, new String[] { input }, cause);
    }

    /**
     * Creates the exception for the input of an integer field, that is not a
     * whole number of the range of the field.
     *
     * @param fieldLabel - label of the field
     * @param input - input as the user typed it
     * @param minValue - smallest value of the field
     * @param maxValue - largest value of the field
     * @param cause - exception of the conversion or <code>null</code>
     * @return exception
     */
    public static InvalidFieldValueException notAWholeNumber(String fieldLabel, String input, long minValue, long maxValue, Throwable cause) {
        return new InvalidFieldValueException(NOT_A_WHOLE_NUMBER, fieldLabel,
            new String[] { input, Long.toString(minValue), Long.toString(maxValue) }, cause);
    }

    /**
     * Creates the exception for the value of a decimal field, that does not fit
     * into the field: too large, too many decimal positions or no digit left
     * for the negative sign.
     *
     * @param fieldLabel - label of the field
     * @param value - value of the input
     * @param length - total number of digits of the field
     * @param decimalPositions - number of decimal positions of the field
     * @param cause - exception of the conversion or <code>null</code>
     * @return exception
     */
    public static InvalidFieldValueException valueDoesNotFit(String fieldLabel, BigDecimal value, int length, int decimalPositions, Throwable cause) {
        return new InvalidFieldValueException(VALUE_DOES_NOT_FIT, fieldLabel,
            new String[] { value.toPlainString(), Integer.toString(length), Integer.toString(decimalPositions) }, cause);
    }

    /**
     * Creates the exception for the value of a field, whose converted text does
     * not fit into the bytes of the field.
     *
     * @param fieldLabel - label of the field
     * @param cause - exception, that tells the number of bytes
     * @return exception
     */
    public static InvalidFieldValueException textDoesNotFit(String fieldLabel, TextDoesNotFitException cause) {

        if (cause.isTooLong()) {
            return new InvalidFieldValueException(TEXT_TOO_LONG, fieldLabel,
                new String[] { Integer.toString(cause.getNeededBytes()), Integer.toString(cause.getLength()) }, cause);
        } else {
            return new InvalidFieldValueException(REST_NOT_FILLABLE, fieldLabel,
                new String[] { Integer.toString(cause.getRemainingBytes()), Integer.toString(cause.getCcsid()) }, cause);
        }
    }

    /**
     * Returns the label of the field.
     *
     * @return label of the field
     */
    public String getFieldLabel() {
        return fieldLabel;
    }

    /**
     * Returns the English message.
     */
    @Override
    public String getMessage() {
        return MessageFormat.format(getText(), getArguments());
    }

    /**
     * Returns the message in the language of the user.
     */
    @Override
    public String getLocalizedMessage() {
        return Messages.bind(getLocalizedText(), getArguments());
    }

    /**
     * Returns the name of the class and the English message, without
     * {@link Messages}.
     */
    @Override
    public String toString() {
        return getClass().getName() + ": " + getMessage(); //$NON-NLS-1$
    }

    private String getText() {

        switch (kind) {
        case NOT_A_NUMBER:
            return TEXT_NOT_A_NUMBER;
        case NOT_A_WHOLE_NUMBER:
            return TEXT_NOT_A_WHOLE_NUMBER;
        case VALUE_DOES_NOT_FIT:
            return TEXT_VALUE_DOES_NOT_FIT;
        case TEXT_TOO_LONG:
            return TEXT_TEXT_TOO_LONG;
        default:
            return TEXT_REST_NOT_FILLABLE;
        }
    }

    private String getLocalizedText() {

        switch (kind) {
        case NOT_A_NUMBER:
            return Messages.DataSpaceEditor_Field_A_not_a_number_B;
        case NOT_A_WHOLE_NUMBER:
            return Messages.DataSpaceEditor_Field_A_not_a_whole_number_B_C_D;
        case VALUE_DOES_NOT_FIT:
            return Messages.DataSpaceEditor_Field_A_value_B_does_not_fit_C_D;
        case TEXT_TOO_LONG:
            return Messages.DataSpaceEditor_Field_A_needs_B_bytes_C;
        default:
            return Messages.DataSpaceEditor_Field_A_cannot_fill_B_bytes_C;
        }
    }

    private Object[] getArguments() {

        Object[] arguments = new Object[values.length + 1];
        arguments[0] = fieldLabel;
        System.arraycopy(values, 0, arguments, 1, values.length);

        return arguments;
    }
}
