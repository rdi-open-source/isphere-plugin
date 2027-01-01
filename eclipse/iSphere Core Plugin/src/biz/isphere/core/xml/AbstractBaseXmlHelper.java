/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.xml;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.UnsupportedEncodingException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.regex.Pattern;

import javax.xml.stream.XMLEventReader;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import javax.xml.stream.events.Attribute;
import javax.xml.stream.events.XMLEvent;

import biz.isphere.base.internal.BooleanHelper;
import biz.isphere.base.internal.IntHelper;
import biz.isphere.core.search.GenericSearchOption;
import biz.isphere.core.search.MatchOption;

public abstract class AbstractBaseXmlHelper {

    /**
     * Encoding of the XML files, that iSphere writes.
     */
    public static final String XML_ENCODING = "UTF-8"; //$NON-NLS-1$

    public static final String XML_VERSION = "1.0"; //$NON-NLS-1$

    private static final String CUSTOM_FORMAT_STRING = "yyyy-MM-dd HH:mm:ss.S";

    private static final String XML_DECLARATION_START = "<?xml"; //$NON-NLS-1$
    private static final String XML_DECLARATION_END = "?>"; //$NON-NLS-1$
    private static final Pattern ENCODING_PSEUDO_ATTRIBUTE = Pattern.compile("\\sencoding\\s*="); //$NON-NLS-1$
    private static final int MAX_XML_DECLARATION_LENGTH = 200;
    private static final String HEAD_CHARSET = "ISO-8859-1"; //$NON-NLS-1$
    private static final String NATIVE_ENCODING = "native.encoding"; //$NON-NLS-1$
    private static final String SUN_JNU_ENCODING = "sun.jnu.encoding"; //$NON-NLS-1$

    private static SimpleDateFormat timestampFormat = new SimpleDateFormat(CUSTOM_FORMAT_STRING);

    private static volatile String fallbackCharsetName;

    /**
     * Returns a reader for an XML file, that iSphere or XStream wrote. See
     * {@link #createTolerantXMLEventReader(InputStream)}.
     */
    protected static XMLEventReader createXMLEventReader(File file) throws FileNotFoundException, XMLStreamException {
        return createTolerantXMLEventReader(file);
    }

    /**
     * Returns a reader for an XML file, that iSphere or XStream wrote. See
     * {@link #createTolerantXMLEventReader(InputStream)}.
     *
     * @param file - XML file
     * @return reader of the XML events of the file
     * @throws FileNotFoundException - the file does not exist
     * @throws XMLStreamException - the file could not be read
     */
    public static XMLEventReader createTolerantXMLEventReader(File file) throws FileNotFoundException, XMLStreamException {

        InputStream inputStream = new FileInputStream(file);
        try {
            return createTolerantXMLEventReader(inputStream);
        } finally {
            closeQuietly(inputStream);
        }
    }

    /**
     * Returns a reader for an XML document, that iSphere or XStream wrote. The
     * reader reads the whole stream, but does not close it.
     * <p>
     * A document with a byte order mark or with an encoding in its XML
     * declaration is read as the XML parser reads it. A document without, that
     * XStream 1.4.7 wrote (no XML declaration) or iSphere 6.1.2 to 6.3
     * (declaration without encoding), is read as UTF-8, if it is valid UTF-8,
     * else with the charset of the platform, in which these versions wrote it.
     *
     * @param inputStream - stream with the XML document
     * @return reader of the XML events of the document
     * @throws XMLStreamException - the document could not be read
     */
    public static XMLEventReader createTolerantXMLEventReader(InputStream inputStream) throws XMLStreamException {

        byte[] bytes;
        try {
            bytes = readAllBytes(inputStream);
        } catch (IOException e) {
            throw new XMLStreamException(e);
        }

        XMLInputFactory inputFactory = XMLInputFactory.newInstance();

        if (hasByteOrderMark(bytes) || hasDeclaredEncoding(bytes)) {
            return inputFactory.createXMLEventReader(new ByteArrayInputStream(bytes));
        }

        return inputFactory.createXMLEventReader(new StringReader(decodeUndeclared(bytes)));
    }

    /**
     * Sets the charset, that reads XML documents without declared encoding,
     * that are not valid UTF-8. For unit tests, that must not depend on the
     * platform.
     *
     * @param charsetName - name of the charset or <code>null</code> for the
     *        charset of the platform
     */
    public static void setFallbackCharset(String charsetName) {
        fallbackCharsetName = charsetName;
    }

    /**
     * Returns the charset, that reads XML documents without declared encoding,
     * that are not valid UTF-8: the charset of the platform, in which XStream
     * 1.4.7 and the XML writers of iSphere 6.1.2 to 6.3 wrote them. Since Java
     * 18 the default charset is UTF-8 and "native.encoding" (Java 17+) names
     * the charset of the platform. Before, "sun.jnu.encoding" names it, also if
     * RDi was started with another "file.encoding", e.g. UTF-8.
     */
    private static String getFallbackCharset() {

        if (fallbackCharsetName != null) {
            return fallbackCharsetName;
        }

        String nativeEncoding = getSupportedCharsetProperty(NATIVE_ENCODING);
        if (nativeEncoding != null) {
            return nativeEncoding;
        }

        String jnuEncoding = getSupportedCharsetProperty(SUN_JNU_ENCODING);
        if (jnuEncoding != null) {
            return jnuEncoding;
        }

        return Charset.defaultCharset().name();
    }

    private static String getSupportedCharsetProperty(String key) {

        String charsetName = System.getProperty(key);
        if (charsetName == null) {
            return null;
        }

        try {
            if (Charset.isSupported(charsetName)) {
                return charsetName;
            }
        } catch (IllegalArgumentException e) {
            // Illegal charset name.
        }

        return null;
    }

    private static String decodeUndeclared(byte[] bytes) throws XMLStreamException {

        CharsetDecoder utf8Decoder = Charset.forName(XML_ENCODING).newDecoder();
        utf8Decoder.onMalformedInput(CodingErrorAction.REPORT);
        utf8Decoder.onUnmappableCharacter(CodingErrorAction.REPORT);

        try {
            return utf8Decoder.decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            try {
                return new String(bytes, getFallbackCharset());
            } catch (UnsupportedEncodingException e2) {
                throw new XMLStreamException(e2);
            }
        }
    }

    private static boolean hasByteOrderMark(byte[] bytes) {

        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF) {
            return true; // UTF-8
        }

        if (bytes.length >= 2) {
            int first = bytes[0] & 0xFF;
            int second = bytes[1] & 0xFF;
            if ((first == 0xFE && second == 0xFF) || (first == 0xFF && second == 0xFE)) {
                return true; // UTF-16
            }
        }

        return false;
    }

    private static boolean hasDeclaredEncoding(byte[] bytes) {

        String head;
        try {
            head = new String(bytes, 0, Math.min(bytes.length, MAX_XML_DECLARATION_LENGTH), HEAD_CHARSET);
        } catch (UnsupportedEncodingException e) {
            return false;
        }

        if (!head.startsWith(XML_DECLARATION_START)) {
            return false;
        }

        int end = head.indexOf(XML_DECLARATION_END);
        if (end < 0) {
            return false;
        }

        return ENCODING_PSEUDO_ATTRIBUTE.matcher(head.substring(0, end)).find();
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

    /**
     * Closes a stream and ignores an error, e.g. in a <i>finally</i> block,
     * where the error must not hide the one, that ended the work with the
     * stream.
     *
     * @param closeable - stream to close, may be <code>null</code>
     */
    public static void closeQuietly(Closeable closeable) {

        if (closeable == null) {
            return;
        }

        try {
            closeable.close();
        } catch (IOException e) {
            // Ignore the error.
        }
    }

    public static boolean isStartElement(XMLEvent event) {
        return event.isStartElement();
    }

    public static boolean isEndElement(XMLEvent event) {
        return event.isEndElement();
    }

    protected static String getElementName(XMLEvent event) {

        if (isStartElement(event)) {
            return event.asStartElement().getName().getLocalPart();
        } else if (isEndElement(event)) {
            return event.asEndElement().getName().getLocalPart();
        } else {
            throw new IllegalArgumentException("XML event is not an end element event.");
        }
    }

    public static XmlAttributes getElementAttributes(XMLEvent event) {

        if (isStartElement(event)) {

            HashMap<String, XmlAttribute> attributes = new HashMap<String, XmlAttribute>();

            @SuppressWarnings("unchecked")
            Iterator<Attribute> it = event.asStartElement().getAttributes();
            while (it.hasNext()) {
                Attribute attribute = it.next();
                String name = attribute.getName().getLocalPart();
                String value = attribute.getValue();
                attributes.put(name, new XmlAttribute(name, value));
            }

            XmlAttributes xmlAttributes = new XmlAttributes(attributes);

            return xmlAttributes;
        } else {
            throw new IllegalArgumentException("XML event is not a start element event.");
        }
    }

    /*
     * XML parser helper procedures
     */

    protected static String xmlToString(String xml) {
        return xml;
    }

    protected static int xmlToInteger(String xml) {
        return IntHelper.tryParseInt(xml, 0);
    }

    protected static boolean xmlToBoolean(String value) {
        return xmlToBoolean(value, false);
    }

    protected static boolean xmlToBoolean(String value, boolean defaultValue) {
        return BooleanHelper.tryParseBoolean(value, defaultValue);
    }

    public static Timestamp xmlToTimestamp(String timestamp) throws ParseException {
        return new Timestamp(timestampFormat.parse(timestamp).getTime());
    }

    public static MatchOption xmlToMatchOption(String matchOption) throws ParseException {
        return MatchOption.valueOf(matchOption);
    }

    public static GenericSearchOption.Key xmlToGenericSearchOption_Key(String key) throws ParseException {
        return GenericSearchOption.Key.valueOf(key);
    }

    protected static void startElementCharacters(StringBuilder elementData, XMLEvent event) {
        clearElementCharacters(elementData);
    }

    protected static void collectElementCharacters(StringBuilder elementData, XMLEvent event) {

        if (event.isCharacters()) {
            elementData.append(event.asCharacters().getData());
        }
    }

    protected static void clearElementCharacters(StringBuilder elementData) {
        elementData.replace(0, elementData.length(), ""); //$NON-NLS-1$
    }

    /*
     * XML writer helper procedures
     */

    protected static String objectToXml(Object value) {

        if (value instanceof String) {
            return stringToXml((String)value);
        } else if (value instanceof Integer) {
            return integerToXml((Integer)value);
        } else if (value instanceof Boolean) {
            return booleanToXml((Boolean)value);
        } else if (value instanceof Timestamp) {
            return timestampToXml((Timestamp)value);
        } else if (value instanceof MatchOption) {
            return matchOptionToXml((MatchOption)value);
        } else {
            throw new IllegalArgumentException("Unexpected value of parameter 'value': " + value.getClass().getName());
        }
    }

    protected static String stringToXml(String value) {
        return value;
    }

    protected static String integerToXml(int value) {
        return Integer.toString(value);
    }

    protected static String booleanToXml(boolean value) {
        return Boolean.toString(value);
    }

    public static String timestampToXml(Timestamp timestamp) {
        return timestampFormat.format(timestamp);
    }

    public static String matchOptionToXml(MatchOption matchOption) {
        return matchOption.name();
    }

    protected static XMLPrettyPrintWriter createXMLStreamWriter(FileOutputStream fileOutputStream) throws FileNotFoundException, XMLStreamException {

        XMLOutputFactory outputFactory = XMLOutputFactory.newInstance();
        XMLStreamWriter streamWriter = outputFactory.createXMLStreamWriter(fileOutputStream, XML_ENCODING);

        return new XMLPrettyPrintWriter(streamWriter);
    }

    protected static void createNode(XMLPrettyPrintWriter eventWriter, String name, int value) throws XMLStreamException {
        createNode(eventWriter, name, integerToXml(value));
    }

    protected static void createNode(XMLPrettyPrintWriter eventWriter, String name, boolean value) throws XMLStreamException {
        createNode(eventWriter, name, booleanToXml(value));
    }

    protected static void createNode(XMLPrettyPrintWriter eventWriter, String name, String value) throws XMLStreamException {

        eventWriter.writeStartElement(name);
        eventWriter.writeCharacters(stringToXml(value));
        eventWriter.writeEndElement();
    }

    protected static void createNode(XMLPrettyPrintWriter eventWriter, String name, String value, Map<String, String> attributes)
        throws XMLStreamException {

        eventWriter.writeStartElement(name);
        eventWriter.writeElementAttributes(attributes);
        eventWriter.writeCharacters(stringToXml(value));
        eventWriter.writeEndElement();
    }

    protected static void createNode(XMLPrettyPrintWriter eventWriter, String name, Timestamp value) throws XMLStreamException {

        eventWriter.writeStartElement(name);
        eventWriter.writeCharacters(timestampToXml(value));
        eventWriter.writeEndElement();
    }

    protected static void createNode(XMLPrettyPrintWriter eventWriter, String name, MatchOption value) throws XMLStreamException {

        eventWriter.writeStartElement(name);
        eventWriter.writeCharacters(matchOptionToXml(value));
        eventWriter.writeEndElement();
    }
}
