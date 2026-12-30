/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace;

import java.beans.PropertyVetoException;
import java.io.IOException;
import java.math.BigDecimal;

import com.ibm.as400.access.AS400;
import com.ibm.as400.access.AS400Exception;
import com.ibm.as400.access.AS400SecurityException;
import com.ibm.as400.access.CommandCall;
import com.ibm.as400.access.ErrorCompletingRequestException;

import biz.isphere.base.internal.StringHelper;

/**
 * Shows, changes and creates the value of a decimal data area (*DEC).
 * <p>
 * The value is always shown and written with
 * {@link BigDecimal#toPlainString()}. jt400 writes it with
 * {@link BigDecimal#toString()}, which uses the scientific notation for zero
 * with 7 or more decimal positions and for small values, e.g. <code>0E-9</code>
 * or <code>1E-7</code>. Commands CHGDTAARA and CRTDTAARA reject such a value
 * with message CPD0104. Therefore the commands are run here.
 * <p>
 * The commands run with {@link CommandCall} on the given {@link AS400} object,
 * which is the job, that holds the *EXCLRD lock of the data area (tested
 * 2026-12-30).
 */
public final class DecimalDataAreaValue {

    private DecimalDataAreaValue() {
    }

    /**
     * Returns the number of characters, that the longest value of a decimal
     * data area needs: the digits, the sign, the decimal point and the zero in
     * front of the decimal point, if all digits are decimal positions.
     *
     * @param length - total number of digits (parameter LEN of CRTDTAARA)
     * @param decimalPositions - number of decimal positions
     * @return maximum length of the value as text
     */
    public static int getTextLimit(int length, int decimalPositions) {

        int textLimit = length + 1;

        if (decimalPositions > 0) {
            textLimit++;
            if (decimalPositions == length) {
                textLimit++;
            }
        }

        return textLimit;
    }

    /**
     * Returns the value as text without scientific notation.
     *
     * @param value - value of the data area or <code>null</code>
     * @return value as text or <code>null</code>
     */
    public static String toText(BigDecimal value) {

        if (value == null) {
            return null;
        }

        return value.toPlainString();
    }

    /**
     * Returns the command, that changes the value of a decimal data area.
     *
     * @param library - library of the data area
     * @param name - name of the data area
     * @param value - new value
     * @return command CHGDTAARA
     */
    public static String getChangeCommand(String library, String name, BigDecimal value) {

        StringBuilder command = new StringBuilder();
        command.append("QSYS/CHGDTAARA DTAARA("); //$NON-NLS-1$
        command.append(library);
        command.append("/"); //$NON-NLS-1$
        command.append(name);
        command.append(") VALUE("); //$NON-NLS-1$
        command.append(value.toPlainString());
        command.append(")"); //$NON-NLS-1$

        return command.toString();
    }

    /**
     * Returns the command, that creates a decimal data area.
     *
     * @param library - library of the data area
     * @param name - name of the data area
     * @param length - total number of digits
     * @param decimalPositions - number of decimal positions
     * @param value - initial value
     * @param text - text description; the apostrophes are doubled here
     * @param authority - public authority, e.g. <code>*LIBCRTAUT</code>
     * @return command CRTDTAARA
     */
    public static String getCreateCommand(String library, String name, int length, int decimalPositions, BigDecimal value, String text,
        String authority) {

        StringBuilder command = new StringBuilder();
        command.append("QSYS/CRTDTAARA DTAARA("); //$NON-NLS-1$
        command.append(library);
        command.append("/"); //$NON-NLS-1$
        command.append(name);
        command.append(") TYPE(*DEC) LEN("); //$NON-NLS-1$
        command.append(length);
        command.append(" "); //$NON-NLS-1$
        command.append(decimalPositions);
        command.append(") VALUE("); //$NON-NLS-1$
        command.append(value.toPlainString());
        command.append(") TEXT("); //$NON-NLS-1$
        command.append(StringHelper.addQuotes(text));
        command.append(") AUT("); //$NON-NLS-1$
        command.append(authority);
        command.append(")"); //$NON-NLS-1$

        return command.toString();
    }

    /**
     * Changes the value of a decimal data area.
     *
     * @param system - system of the data area
     * @param library - library of the data area
     * @param name - name of the data area
     * @param value - new value
     * @throws AS400Exception with the first message, if the command fails
     */
    public static void write(AS400 system, String library, String name, BigDecimal value)
        throws AS400SecurityException, ErrorCompletingRequestException, IOException, InterruptedException, PropertyVetoException {

        runCommand(system, getChangeCommand(library, name, value));
    }

    /**
     * Creates a decimal data area.
     *
     * @param system - system of the data area
     * @param library - library of the data area
     * @param name - name of the data area
     * @param length - total number of digits
     * @param decimalPositions - number of decimal positions
     * @param value - initial value
     * @param text - text description; the apostrophes are doubled here
     * @param authority - public authority, e.g. <code>*LIBCRTAUT</code>
     * @throws AS400Exception with the first message, if the command fails
     */
    public static void create(AS400 system, String library, String name, int length, int decimalPositions, BigDecimal value, String text,
        String authority) throws AS400SecurityException, ErrorCompletingRequestException, IOException, InterruptedException, PropertyVetoException {

        runCommand(system, getCreateCommand(library, name, length, decimalPositions, value, text, authority));
    }

    private static void runCommand(AS400 system, String command)
        throws AS400SecurityException, ErrorCompletingRequestException, IOException, InterruptedException, PropertyVetoException {

        CommandCall commandCall = new CommandCall(system);
        if (!commandCall.run(command)) {
            throw new AS400Exception(commandCall.getMessageList());
        }
    }
}
