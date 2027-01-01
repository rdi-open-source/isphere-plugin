/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.xml;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Fixtures and expected values of the XML tests, next to the test classes.
 */
public final class XmlTestResources {

    /**
     * XML declaration, that the XML writers of iSphere write.
     */
    public static final String UTF8_XML_DECLARATION = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>";

    private XmlTestResources() {
    }

    /**
     * Returns a fixture as a file.
     *
     * @param resourcePath - path of the fixture, e.g.
     *        biz/isphere/junit/xml/sourcefilesearch/SourceFileSearchResult-v6.1.1.srcfsr
     * @return file of the fixture
     */
    public static File getFile(String resourcePath) throws Exception {

        URL url = XmlTestResources.class.getClassLoader().getResource(resourcePath);
        if (url == null) {
            throw new FileNotFoundException("Resource not found: " + resourcePath);
        }

        return Paths.get(url.toURI()).toFile();
    }

    /**
     * Returns the text of a file with expected values (UTF-8, LF).
     *
     * @param resourcePath - path of the file
     * @return its text with LF as line separator
     */
    public static String readExpected(String resourcePath) throws Exception {

        InputStream inputStream = XmlTestResources.class.getClassLoader().getResourceAsStream(resourcePath);
        if (inputStream == null) {
            throw new FileNotFoundException("Resource not found: " + resourcePath);
        }

        try {
            byte[] bytes = readAllBytes(inputStream);
            return new String(bytes, StandardCharsets.UTF_8).replace("\r\n", "\n");
        } finally {
            inputStream.close();
        }
    }

    /**
     * Creates an empty temporary file, that is deleted when the JVM ends.
     */
    public static File createTempFile(String prefix, String suffix) throws IOException {

        File file = File.createTempFile(prefix, suffix);
        file.deleteOnExit();

        return file;
    }

    /**
     * Returns whether a file has valid UTF-8 bytes.
     */
    public static boolean isValidUtf8(File file) throws IOException {

        try {
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(Files.readAllBytes(file.toPath())));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }

    /**
     * Returns the start of a file as ISO-8859-1 text, e.g. to check its XML
     * declaration.
     */
    public static String readHead(File file, int length) throws IOException {

        byte[] bytes = Files.readAllBytes(file.toPath());

        return new String(bytes, 0, Math.min(length, bytes.length), StandardCharsets.ISO_8859_1);
    }

    private static byte[] readAllBytes(InputStream inputStream) throws IOException {

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = inputStream.read(buffer)) != -1) {
            outputStream.write(buffer, 0, count);
        }

        return outputStream.toByteArray();
    }
}
