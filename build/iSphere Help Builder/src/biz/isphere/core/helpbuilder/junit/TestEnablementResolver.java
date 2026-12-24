/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.helpbuilder.junit;

import static org.junit.Assert.assertEquals;

import java.util.Collections;

import org.junit.Test;

import biz.isphere.core.helpbuilder.EnablementResolver;

public class TestEnablementResolver {

    private static final String INSTALLED = "<test property=\"org.eclipse.core.runtime.isBundleInstalled\" args=\"a.help\" />";
    private static final String MISSING = "<test property=\"org.eclipse.core.runtime.isBundleInstalled\" args=\"b.help\" />";

    @Test
    public void testElementIsRemovedIfTheBundleIsMissing() {
        assertResolved("<p></p>", "<p><span>Text" + enablement(platform(MISSING)) + "</span></p>");
        assertResolved("<p><span>Text</span></p>", "<p><span>Text" + enablement(platform(INSTALLED)) + "</span></p>");
    }

    @Test
    public void testExactlyOneOfTwoSentencesRemains() {
        assertResolved("<p>A. \n<span>Second.</span></p>", "<p>A. <span>First, see <a href=\"b.html\">B</a>." + enablement(platform(MISSING))
            + "</span>\n<span>Second." + enablement("<not>" + platform(MISSING) + "</not>") + "</span></p>");
    }

    @Test
    public void testAndOr() {
        assertResolved("<p></p>", "<p><b>Text" + enablement("<and>" + platform(INSTALLED) + platform(MISSING) + "</and>") + "</b></p>");
        assertResolved("<p><b>Text</b></p>", "<p><b>Text" + enablement("<or>" + platform(MISSING) + platform(INSTALLED) + "</or>") + "</b></p>");
        assertResolved("<p></p>", "<p><b>Text" + enablement("<or>" + platform(MISSING) + "</or>") + "</b></p>");
        assertResolved("<p></p>", "<p><b>Text" + enablement(platform(INSTALLED) + platform(MISSING)) + "</b></p>");
    }

    @Test
    public void testInnermostElementIsRemoved() {
        assertResolved("<div><span>A</span><br /><span></span></div>", "<div><span>A</span><br /><span><span>B<i>C</i>" + enablement(platform(MISSING))
            + "</span></span></div>");
    }

    @Test
    public void testCommentsAreKept() {
        String comment = "<!-- <span> " + enablement(platform(MISSING)) + " -->";
        assertResolved("<p>" + comment + "</p>", "<p>" + comment + "<span>Text" + enablement(platform(MISSING)) + "</span></p>");
    }

    @Test
    public void testElementWithUnsupportedExpressionIsKept() {
        assertResolved("<p><b>Text</b></p>", "<p><b>Text" + enablement("<not><systemTest property=\"a\" value=\"b\" /></not>") + "</b></p>");
        assertResolved("<p><b>Text</b></p>", "<p><b>Text" + enablement("<with variable=\"x\">" + MISSING + "</with>") + "</b></p>");
    }

    @Test
    public void testBundleNameWithQuotesOrBlanks() {
        assertResolved("<p><b>Text</b></p>", "<p><b>Text" + enablement(platform(INSTALLED.replace("a.help", "'a.help'"))) + "</b></p>");
        assertResolved("<p><b>Text</b></p>", "<p><b>Text" + enablement(platform(INSTALLED.replace("a.help", " a.help "))) + "</b></p>");
        assertResolved("<p></p>", "<p><b>Text" + enablement(platform(MISSING.replace("b.help", "'b.help'"))) + "</b></p>");
    }

    @Test
    public void testEndOfTagInAttribute() {
        assertResolved("<p>12</p>", "<p>1<span title=\"x/>y\">Text" + enablement(platform(MISSING)) + "</span>2</p>");
        assertResolved("<p>12</p>", "<p>1<span>A<span title='x/>y'>B</span>C" + enablement(platform(MISSING)) + "</span>2</p>");
    }

    @Test
    public void testPageWithoutEnablementIsNotChanged() {
        String html = "<p>Text \u00fc<br><img src=\"a.png\"></p>\r\n";
        assertResolved(html, html);
    }

    private void assertResolved(String expected, String html) {
        assertEquals(expected, new EnablementResolver(Collections.singleton("a.help")).resolve(html, "test.html"));
    }

    private String enablement(String expression) {
        return "<enablement>\n   " + expression + "\n</enablement>";
    }

    private String platform(String expression) {
        return "<with variable=\"platform\">" + expression + "</with>";
    }
}
