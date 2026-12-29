/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.dataspace.file;

import biz.isphere.base.internal.ExceptionHelper;
import biz.isphere.core.Messages;

/**
 * Turns the errors of the data space files and of the transfer into messages
 * for the user.
 */
public final class DataSpaceFileMessages {

    private DataSpaceFileMessages() {
    }

    public static String getMessage(DataSpaceFileError error) {

        String value1 = Integer.toString(error.getValue1());
        String value2 = Integer.toString(error.getValue2());

        switch (error.getReason()) {
        case DataSpaceFileError.EMPTY:
            return Messages.DataSpaceFile_Error_empty;
        case DataSpaceFileError.TOO_LONG:
            return Messages.bind(Messages.DataSpaceFile_Error_too_long_A_B, value1, value2);
        case DataSpaceFileError.WRONG_LENGTH:
            return Messages.bind(Messages.DataSpaceFile_Error_wrong_length_A_B, value1, value2);
        case DataSpaceFileError.INVALID_DECIMAL_LENGTH:
            return Messages.bind(Messages.DataSpaceFile_Error_invalid_decimal_length_A_B, value1, value2);
        case DataSpaceFileError.INVALID_PACKED_VALUE:
            return Messages.DataSpaceFile_Error_invalid_packed_value;
        case DataSpaceFileError.INVALID_LOGICAL_VALUE:
            return Messages.DataSpaceFile_Error_invalid_logical_value;
        default:
            return Messages.DataSpaceFile_Error_type_unknown;
        }
    }

    /**
     * Returns the message of an exception, that the transfer, the file I/O or
     * jt400 threw.
     *
     * @param e - the exception
     * @return message for the user
     */
    public static String getMessage(Throwable e) {

        if (e instanceof DataSpaceTransferException) {
            return getMessage((DataSpaceTransferException)e);
        }

        if (e instanceof DataSpaceFileWriteException) {
            DataSpaceFileWriteException writeException = (DataSpaceFileWriteException)e;
            if (writeException.getReason() == DataSpaceFileWriteException.READ_ONLY) {
                return Messages.bind(Messages.DataSpaceFile_File_A_is_read_only, writeException.getFile().getPath());
            }
            return Messages.bind(Messages.DataSpaceFile_File_A_not_replaced_B, writeException.getFile().getPath(),
                writeException.getTmpFile().getPath());
        }

        return ExceptionHelper.getLocalizedMessage(e);
    }

    private static String getMessage(DataSpaceTransferException e) {

        switch (e.getReason()) {
        case DataSpaceTransferException.UNSUPPORTED_DATA_AREA_TYPE:
            return Messages.bind(Messages.DataSpaceFile_Unsupported_data_area_type_A, e.getValue1());
        case DataSpaceTransferException.OBJECT_TYPE_MISMATCH:
            return Messages.bind(Messages.DataSpaceFile_Object_type_mismatch_A_B, e.getValue1(), e.getValue2());
        case DataSpaceTransferException.DATA_AREA_TYPE_MISMATCH:
            return Messages.bind(Messages.DataSpaceFile_Data_area_type_mismatch_A_B, e.getValue1(), e.getValue2());
        case DataSpaceTransferException.LENGTH_MISMATCH:
            return Messages.bind(Messages.DataSpaceFile_Length_mismatch_A_B, e.getValue1(), e.getValue2());
        case DataSpaceTransferException.TARGET_CHANGED:
            return Messages.bind(Messages.DataSpaceFile_Target_changed_A, e.getValue1());
        case DataSpaceTransferException.LOCK_FAILED:
            return e.getValue1();
        case DataSpaceTransferException.INVALID_CONTENT:
            return getMessage(e.getContentError());
        case DataSpaceTransferException.LAST_BYTE_NOT_WRITABLE:
            return Messages.bind(Messages.DataSpaceFile_Last_byte_not_writable_A, e.getValue1());
        default:
            return e.getLocalizedMessage();
        }
    }
}
