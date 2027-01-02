/*******************************************************************************
 * Copyright (c) 2012-2027 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.swt.widgets.hexeditor;

import java.io.IOException;

/**
 * Thrown, when the copied bytes are not pasted in overwrite mode, because they
 * are more than the bytes from the position of the paste to the end of the
 * content. Nothing has been pasted then.
 */
public class CopyDoesNotFitException extends IOException {

    private static final long serialVersionUID = -2936471585926163045L;

    private final long copyLength;
    private final long availableLength;

    /**
     * Creates the exception.
     *
     * @param copyLength - number of the copied bytes
     * @param availableLength - number of the bytes from the position of the
     *        paste to the end of the content
     */
    public CopyDoesNotFitException(long copyLength, long availableLength) {
        super("The copy of " + copyLength + " bytes does not fit into the " + availableLength + " bytes up to the end."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        this.copyLength = copyLength;
        this.availableLength = availableLength;
    }

    /**
     * Returns the number of the copied bytes.
     */
    public long getCopyLength() {
        return copyLength;
    }

    /**
     * Returns the number of the bytes from the position of the paste to the end
     * of the content.
     */
    public long getAvailableLength() {
        return availableLength;
    }
}
