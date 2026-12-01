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
import java.util.Collection;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.io.FileUtils;

import biz.isphere.core.helpbuilder.model.Project;
import biz.isphere.core.helpbuilder.utils.LogUtil;

/**
 * Resolves the includes of the Eclipse help in the copied help pages, because
 * a web browser does not know them:
 *
 * <pre>
 * &lt;include path="plugin-id/html/copyright.html/copyright" /&gt;
 * </pre>
 *
 * The include is replaced with the element of the given id of the given file
 * of the help project with the given Bundle-SymbolicName, as the help server
 * of Eclipse does. Pages without an include are not changed. An include that
 * cannot be resolved is logged and left unchanged.
 * <p>
 * The pages are read and written as ISO-8859-1, which maps every byte to one
 * character. So the bytes of a page are kept, whatever its encoding is, and
 * the bytes of the included element are copied as they are.
 */
public class IncludeResolver {

    private static final String BYTE_ENCODING = "ISO-8859-1";
    private static final String[] HTML_EXTENSIONS = new String[] { "html", "htm" };
    private static final int MAX_DEPTH = 10;

    private static final Pattern INCLUDE = Pattern.compile("<include\\s+path\\s*=\\s*\"([^\"]*)\"\\s*(?:/>|>\\s*</include\\s*>)",
        Pattern.CASE_INSENSITIVE);

    private Project[] projects;

    public IncludeResolver(Project[] projects) {
        this.projects = projects;
    }

    /**
     * Resolves the includes of all html files of a directory and its
     * subdirectories.
     *
     * @param directory - directory with the copied help pages
     */
    public void resolveIncludes(File directory) throws IOException {

        Collection<File> files = FileUtils.listFiles(directory, HTML_EXTENSIONS, true);
        for (File file : files) {
            String html = FileUtils.readFileToString(file, BYTE_ENCODING);
            if (!INCLUDE.matcher(html).find()) {
                continue;
            }
            String resolvedHtml = resolve(html, file.getPath(), 0);
            if (!resolvedHtml.equals(html)) {
                LogUtil.debug("Resolved includes of: " + file);
                FileUtils.writeStringToFile(file, resolvedHtml, BYTE_ENCODING);
            }
        }
    }

    private String resolve(String html, String page, int depth) throws IOException {

        Matcher matcher = INCLUDE.matcher(html);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String element = loadElement(matcher.group(1), page);
            if (element == null) {
                element = matcher.group();
            } else if (depth < MAX_DEPTH) {
                element = resolve(element, page, depth + 1);
            } else {
                LogUtil.warn("Includes nested too deeply in page " + page + ": " + matcher.group(1));
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(element));
        }
        matcher.appendTail(result);

        return result.toString();
    }

    /**
     * Returns the element of an include path, e.g.
     * <code>plugin-id/html/copyright.html/copyright</code>, or
     * <code>null</code>, if the element cannot be found.
     */
    private String loadElement(String path, String page) throws IOException {

        int firstSlash = path.indexOf('/');
        int lastSlash = path.lastIndexOf('/');
        if (firstSlash <= 0 || lastSlash <= firstSlash || lastSlash == path.length() - 1) {
            LogUtil.warn("Invalid include path in page " + page + ": " + path);
            return null;
        }

        String pluginId = path.substring(0, firstSlash);
        String filePath = path.substring(firstSlash + 1, lastSlash);
        String elementId = path.substring(lastSlash + 1);

        Project project = findProject(pluginId);
        if (project == null) {
            LogUtil.warn("Help project of include not found in page " + page + ": " + path);
            return null;
        }

        File file = new File(project.getPluginPath(), filePath);
        if (!file.isFile()) {
            LogUtil.warn("File of include not found in page " + page + ": " + file);
            return null;
        }

        String element = findElement(FileUtils.readFileToString(file, BYTE_ENCODING), elementId);
        if (element == null) {
            LogUtil.warn("Element '" + elementId + "' of include not found in page " + page + ": " + file);
        }

        return element;
    }

    private Project findProject(String pluginId) {

        for (Project project : projects) {
            if (pluginId.equals(project.getId())) {
                return project;
            }
        }

        return null;
    }

    /**
     * Returns the element with the given id including its start and end tag.
     * Nested elements of the same name are counted.
     */
    private String findElement(String html, String id) {

        Pattern startTag = Pattern.compile("<([a-zA-Z][a-zA-Z0-9]*)\\b[^>]*\\bid\\s*=\\s*[\"']" + Pattern.quote(id) + "[\"'][^>]*>");
        Matcher start = startTag.matcher(html);
        if (!start.find()) {
            return null;
        }

        if (start.group().endsWith("/>")) {
            return start.group();
        }

        String name = start.group(1);
        Matcher tag = Pattern.compile("<(/?)" + name + "\\b[^>]*?(/?)>", Pattern.CASE_INSENSITIVE).matcher(html);
        tag.region(start.end(), html.length());

        int level = 1;
        while (tag.find()) {
            if (tag.group(1).length() > 0) {
                level--;
                if (level == 0) {
                    return html.substring(start.start(), tag.end());
                }
            } else if (tag.group(2).length() == 0) {
                level++;
            }
        }

        return null;
    }
}
