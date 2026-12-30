/*******************************************************************************
 * Copyright (c) project_year-2021 project_team
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.base;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

import biz.isphere.base.internal.ByteHelper;

public class TestByteHelper {

    @Test
    public void testParseHexString() {

        String hexString;
        byte[] expecteds;
        byte[] actuals;

        hexString = "000102030405060708090A0B0C0D0E0F";
        expecteds = new byte[] { 0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F };
        actuals = ByteHelper.parseHexString(hexString);
        assertArrayEquals(expecteds, actuals);

        hexString = "00102030405060708090A0B0C0D0E0F0";
        expecteds = new byte[] { 0x00, 0x10, 0x20, 0x30, 0x40, 0x50, 0x60, 0x70, (byte)0x80, (byte)0x90, (byte)0xA0, (byte)0xB0, (byte)0xC0,
            (byte)0xD0, (byte)0xE0, (byte)0xF0 };
        actuals = ByteHelper.parseHexString(hexString);
        assertArrayEquals(expecteds, actuals);

        hexString = "55AA";
        expecteds = new byte[] { 0x55, (byte)0xAA };
        actuals = ByteHelper.parseHexString(hexString);
        assertArrayEquals(expecteds, actuals);
    }

}
