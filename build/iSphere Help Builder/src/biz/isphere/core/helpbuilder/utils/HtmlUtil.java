/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.helpbuilder.utils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HtmlUtil {

    /**
     * Rest of a tag after its name. A '>' in the value of an attribute does
     * not end the tag.
     */
    private static final String END_OF_TAG = "\\b[^>\"']*+(?:(?:\"[^\"]*+\"|'[^']*+')[^>\"']*+)*+>";

    /**
     * Returns the pattern of the start and end tags of an element. Group 1 is
     * '/' for an end tag, group 2 the name.
     *
     * @param name - regular expression of the name of the element
     */
    public static Pattern getTagPattern(String name) {
        return Pattern.compile("<(/?)(" + name + ")" + END_OF_TAG, Pattern.CASE_INSENSITIVE);
    }

    /**
     * Returns whether a tag is an element without content, e.g.
     * <code>&lt;br /&gt;</code>.
     */
    public static boolean isEmptyElement(String tag) {
        return tag.endsWith("/>");
    }

    /**
     * Returns the position after the end tag of an element. Nested elements of
     * the same name are counted.
     *
     * @param html - html page
     * @param name - name of the element
     * @param startTagEnd - position after the start tag of the element
     * @return position after the end tag or -1, if the element has no end tag
     */
    public static int getEndOfElement(String html, String name, int startTagEnd) {

        Matcher tag = getTagPattern(name).matcher(html);
        tag.region(startTagEnd, html.length());

        int level = 1;
        while (tag.find()) {
            if (tag.group(1).length() > 0) {
                level--;
                if (level == 0) {
                    return tag.end();
                }
            } else if (!isEmptyElement(tag.group())) {
                level++;
            }
        }

        return -1;
    }
}
