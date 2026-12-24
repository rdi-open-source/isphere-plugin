/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.helpbuilder;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.apache.commons.io.FileUtils;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import biz.isphere.core.helpbuilder.model.Project;
import biz.isphere.core.helpbuilder.utils.HtmlUtil;
import biz.isphere.core.helpbuilder.utils.LogUtil;

/**
 * Evaluates the enablements of the Eclipse help in the copied help pages,
 * because a web browser does not know them:
 *
 * <pre>
 * &lt;span&gt;Text&lt;enablement&gt;
 *    &lt;with variable="platform"&gt;
 *       &lt;test property="org.eclipse.core.runtime.isBundleInstalled" args="plugin-id" /&gt;
 *    &lt;/with&gt;
 * &lt;/enablement&gt;&lt;/span&gt;
 * </pre>
 *
 * The element that contains the enablement is removed, if the expression is
 * false, as the help server of Eclipse does. A bundle counts as installed, if
 * it is one of the help projects, because only their pages are in the web help.
 * Supported are the expressions <code>with</code>, <code>and</code>,
 * <code>or</code>, <code>not</code> and the test
 * <code>isBundleInstalled</code>. An element with another expression is logged
 * and kept. In all cases the enablement itself is removed.
 * <p>
 * The pages must be well-formed. They are read and written as ISO-8859-1, see
 * {@link IncludeResolver}.
 */
public class EnablementResolver {

    private static final String BYTE_ENCODING = "ISO-8859-1";
    private static final String[] HTML_EXTENSIONS = new String[] { "html", "htm" };
    private static final String IS_BUNDLE_INSTALLED = "org.eclipse.core.runtime.isBundleInstalled";

    private static final Pattern COMMENT = Pattern.compile("<!--.*?-->", Pattern.DOTALL);
    private static final Pattern ENABLEMENT = Pattern.compile("<enablement\\b[^>]*>.*?</enablement\\s*>", Pattern.DOTALL);
    private static final Pattern TAG = HtmlUtil.getTagPattern("[a-zA-Z][a-zA-Z0-9]*");

    private Set<String> bundles;

    public EnablementResolver(Project[] projects) {
        this(getBundles(projects));
    }

    public EnablementResolver(Set<String> bundles) {
        this.bundles = bundles;
    }

    private static Set<String> getBundles(Project[] projects) {

        Set<String> bundles = new HashSet<String>();
        for (Project project : projects) {
            bundles.add(project.getId());
        }

        return bundles;
    }

    /**
     * Evaluates the enablements of all html files of a directory and its
     * subdirectories.
     *
     * @param directory - directory with the copied help pages
     */
    public void resolveEnablements(File directory) throws IOException {

        Collection<File> files = FileUtils.listFiles(directory, HTML_EXTENSIONS, true);
        for (File file : files) {
            String html = FileUtils.readFileToString(file, BYTE_ENCODING);
            String resolvedHtml = resolve(html, file.getPath());
            if (!resolvedHtml.equals(html)) {
                LogUtil.debug("Resolved enablements of: " + file);
                FileUtils.writeStringToFile(file, resolvedHtml, BYTE_ENCODING);
            }
        }
    }

    /**
     * Evaluates the enablements of a page.
     *
     * @param html - html page
     * @param page - name of the page for messages
     * @return page without enablements
     */
    public String resolve(String html, String page) {

        String result = html;
        int offset = 0;

        // The comments are blanked out, so that their tags are not found, but
        // the positions are the same as in the page.
        Matcher matcher = ENABLEMENT.matcher(blankComments(result));
        while (matcher.find(offset)) {
            int start = matcher.start();
            int end = matcher.end();
            if (!isEnabled(result.substring(start, end), page)) {
                int[] element = findParent(blankComments(result), start, end);
                if (element != null) {
                    start = element[0];
                    end = element[1];
                } else {
                    LogUtil.warn("Element of enablement not found in page " + page);
                }
            }
            result = result.substring(0, start) + result.substring(end);
            offset = start;
            matcher = ENABLEMENT.matcher(blankComments(result));
        }

        return result;
    }

    private String blankComments(String html) {

        StringBuilder result = new StringBuilder(html);
        Matcher matcher = COMMENT.matcher(html);
        while (matcher.find()) {
            for (int i = matcher.start(); i < matcher.end(); i++) {
                result.setCharAt(i, ' ');
            }
        }

        return result.toString();
    }

    /**
     * Returns the start and the end position of the element that contains the
     * enablement, or <code>null</code>, if there is none.
     */
    private int[] findParent(String html, int enablementStart, int enablementEnd) {

        int[] parent = null;

        // The last element that starts before the enablement and ends after it
        // is the innermost one.
        Matcher tag = TAG.matcher(html);
        tag.region(0, enablementStart);
        while (tag.find()) {
            if (tag.group(1).length() == 0 && !HtmlUtil.isEmptyElement(tag.group())) {
                int end = HtmlUtil.getEndOfElement(html, tag.group(2), tag.end());
                if (end >= enablementEnd) {
                    parent = new int[] { tag.start(), end };
                }
            }
        }

        return parent;
    }

    private boolean isEnabled(String enablement, String page) {

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            Element element = factory.newDocumentBuilder().parse(new InputSource(new StringReader(enablement))).getDocumentElement();
            return isTrueForAll(element);
        } catch (Exception e) {
            LogUtil.warn("Enablement ignored in page " + page + ": " + e.getLocalizedMessage());
            return true;
        }
    }

    private boolean isTrueForAll(Element parent) {

        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element && !isTrue((Element)node)) {
                return false;
            }
        }

        return true;
    }

    private boolean isTrueForAny(Element parent) {

        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element && isTrue((Element)node)) {
                return true;
            }
        }

        return false;
    }

    private boolean isTrue(Element expression) {

        String name = expression.getNodeName();
        if ("and".equals(name) || ("with".equals(name) && "platform".equals(expression.getAttribute("variable")))) {
            return isTrueForAll(expression);
        } else if ("or".equals(name)) {
            return isTrueForAny(expression);
        } else if ("not".equals(name)) {
            return !isTrueForAll(expression);
        } else if ("test".equals(name) && IS_BUNDLE_INSTALLED.equals(expression.getAttribute("property"))) {
            return bundles.contains(getArgument(expression));
        }

        throw new IllegalArgumentException("Unsupported expression: " + name);
    }

    /**
     * Returns the argument of a test without blanks and quotes around it, as
     * Eclipse does.
     */
    private String getArgument(Element test) {

        String argument = test.getAttribute("args").trim();
        if (argument.length() >= 2 && argument.startsWith("'") && argument.endsWith("'")) {
            return argument.substring(1, argument.length() - 1);
        }

        return argument;
    }
}
