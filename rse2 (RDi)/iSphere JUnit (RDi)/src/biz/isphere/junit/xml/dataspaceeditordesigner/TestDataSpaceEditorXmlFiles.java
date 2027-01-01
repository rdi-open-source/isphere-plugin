/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.xml.dataspaceeditordesigner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.Arrays;

import org.junit.After;
import org.junit.Test;

import biz.isphere.core.dataspaceeditordesigner.model.AbstractDWidget;
import biz.isphere.core.dataspaceeditordesigner.model.DDecimal;
import biz.isphere.core.dataspaceeditordesigner.model.DEditor;
import biz.isphere.core.dataspaceeditordesigner.model.DReferencedObject;
import biz.isphere.core.dataspaceeditordesigner.model.xml.XMLRegistryHelper;
import biz.isphere.core.xml.AbstractBaseXmlHelper;
import biz.isphere.junit.xml.XmlTestResources;

/**
 * Reads and writes the layouts of the Data Space Editor Designer without
 * XStream.
 * <p>
 * Fixtures:
 * <ul>
 * <li>DataSpaceEditorDesigner-v6.1.1.dtaspced: layout of iSphere 6.1.1, written
 * by XStream 1.4.7. Its expected values in
 * DataSpaceEditorDesigner-v6.1.1.expected.txt were read by XStream 1.4.7 on
 * Java 8 (IBM J9, RDi 9.6) before XStream was removed.</li>
 * <li>DataSpaceEditorDesigner-xstream147-cp1252.dtaspced: the same layout with
 * special characters in the description and the labels, written by XStream
 * 1.4.7 on Java 8 (IBM J9) with Cp1252 as default charset, like RDi 9.6 and 9.8
 * on Windows: no XML declaration, Cp1252 bytes.</li>
 * <li>DataSpaceEditorDesigner-xstream147-utf8.dtaspced: the same, written by
 * XStream 1.4.7 on Java 8 (IBM J9) with file.encoding=UTF-8: no XML
 * declaration, UTF-8 bytes.</li>
 * <li>DataSpaceEditorDesigner-example-HYBRID1.dtaspced: copy of the example
 * layout HYBRID1 of the plug-in (comment with sequence 0, two objects).</li>
 * </ul>
 */
public class TestDataSpaceEditorXmlFiles {

    private static final String PATH = "biz/isphere/junit/xml/dataspaceeditordesigner/";

    private static final String V611 = PATH + "DataSpaceEditorDesigner-v6.1.1.dtaspced";
    private static final String V611_EXPECTED = PATH + "DataSpaceEditorDesigner-v6.1.1.expected.txt";
    private static final String XSTREAM_CP1252 = PATH + "DataSpaceEditorDesigner-xstream147-cp1252.dtaspced";
    private static final String XSTREAM_UTF8 = PATH + "DataSpaceEditorDesigner-xstream147-utf8.dtaspced";
    private static final String HYBRID1 = PATH + "DataSpaceEditorDesigner-example-HYBRID1.dtaspced";
    private static final String XSTREAM_VALUES = PATH + "DataSpaceEditorDesigner-xstream147-values.dtaspced";
    private static final String XSTREAM_VALUES_EXPECTED = PATH + "DataSpaceEditorDesigner-xstream147-values.expected.txt";

    private static final String WINDOWS_1252 = "windows-1252";

    private static final String SPECIAL_DESCRIPTION = "Umlaute \u00e4\u00f6\u00fc\u00df \u20ac & <tag> \"q\" 'a'";
    private static final String SPECIAL_LABEL_1 = "  L\u00e4bel \u20ac & <x>  ";
    private static final String SPECIAL_LABEL_2 = "Tab\there";

    private static final String HYBRID1_EXPECTED = "editor key=0ce657dc-b345-4300-957c-c7c177be6d1b name=[HYBRID1] desc=[Example: iSphere Test User Space And Data Area - All Types] columns=1 equalWidth=false\n"
        + "  DComment label=[Example editor with a subset of fields] offset=-1 length=-1 seq=0 span=1\n"
        + "  DComment label=[*SEPARATOR] offset=-1 length=-1 seq=1 span=1\n" + "  DText label=[Text] offset=50 length=50 seq=2 span=1\n"
        + "  DDecimal label=[Decimal] offset=363 length=6 seq=3 span=1 fraction=2\n" + "  DBoolean label=[Boolean] offset=313 length=1 seq=4 span=1\n"
        + "  ref *LIBL/TSTDTAARA1(*DTAARA) default=false\n" + "  ref *LIBL/TSTUSRSPC1(*USRSPC) default=false\n";

    @After
    public void resetFallbackCharset() {
        AbstractBaseXmlHelper.setFallbackCharset(null);
    }

    @Test
    public void testLayoutOfXStreamIsReadLikeXStream() throws Exception {

        DEditor dEditor = load(V611);

        assertEquals(XmlTestResources.readExpected(V611_EXPECTED), dump(dEditor));
    }

    @Test
    public void testLayoutWithOtherValuesIsReadLikeXStream() throws Exception {

        // Values, that differ from the defaults: columns, equal width,
        // horizontal span and the default editor of an object.
        DEditor dEditor = load(XSTREAM_VALUES);

        assertEquals(XmlTestResources.readExpected(XSTREAM_VALUES_EXPECTED), dump(dEditor));
    }

    @Test
    public void testLayoutOfXStreamInCp1252() throws Exception {

        AbstractBaseXmlHelper.setFallbackCharset(WINDOWS_1252);

        DEditor dEditor = load(XSTREAM_CP1252);

        assertSpecialCharacters(dEditor);
    }

    @Test
    public void testLayoutOfXStreamInUtf8() throws Exception {

        // Valid UTF-8 is read as UTF-8, whatever the charset of the platform.
        AbstractBaseXmlHelper.setFallbackCharset(WINDOWS_1252);

        DEditor dEditor = load(XSTREAM_UTF8);

        assertSpecialCharacters(dEditor);
    }

    @Test
    public void testExampleLayout() throws Exception {

        DEditor dEditor = load(HYBRID1);

        assertEquals(HYBRID1_EXPECTED, dump(dEditor));
    }

    @Test
    public void testExampleLayoutFromStream() throws Exception {

        DEditor dEditor = XMLRegistryHelper.loadRegistryFromXML(new ByteArrayInputStream(readBytes(HYBRID1)));

        assertEquals(HYBRID1_EXPECTED, dump(dEditor));
    }

    @Test
    public void testWriteAndReadAgain() throws Exception {

        AbstractBaseXmlHelper.setFallbackCharset(WINDOWS_1252);

        for (String fixture : new String[] { V611, XSTREAM_CP1252, XSTREAM_UTF8, HYBRID1, XSTREAM_VALUES }) {

            DEditor dEditor = load(fixture);

            File file = XmlTestResources.createTempFile("TestDataSpaceEditorXmlFiles", ".dtaspced");
            try {

                XMLRegistryHelper.saveRegistryToXML(file, dEditor);

                String head = XmlTestResources.readHead(file, XmlTestResources.UTF8_XML_DECLARATION.length());
                assertEquals(fixture, XmlTestResources.UTF8_XML_DECLARATION, head);
                assertTrue(fixture, XmlTestResources.isValidUtf8(file));

                // A fallback charset, that would spoil the text: the written
                // file must not need one.
                AbstractBaseXmlHelper.setFallbackCharset("UTF-16LE");
                assertEquals(fixture, dump(dEditor), dump(XMLRegistryHelper.loadRegistryFromXML(file)));
                AbstractBaseXmlHelper.setFallbackCharset(WINDOWS_1252);

            } finally {
                file.delete();
            }
        }
    }

    @Test
    public void testNoDeclarationValidUtf8() throws Exception {

        AbstractBaseXmlHelper.setFallbackCharset(WINDOWS_1252);

        assertEquals(SPECIAL_DESCRIPTION, loadDescription(layout(null, SPECIAL_DESCRIPTION), "UTF-8"));
    }

    @Test
    public void testDeclarationWithoutEncodingInCp1252() throws Exception {

        // iSphere 6.1.2 to 6.3 wrote like this in RDi 9.8 and 9.9.
        AbstractBaseXmlHelper.setFallbackCharset(WINDOWS_1252);

        assertEquals(SPECIAL_DESCRIPTION, loadDescription(layout("<?xml version=\"1.0\" ?>", SPECIAL_DESCRIPTION), WINDOWS_1252));
    }

    @Test
    public void testDeclaredEncodingIsObeyed() throws Exception {

        // A fallback charset, that would spoil the text.
        AbstractBaseXmlHelper.setFallbackCharset("UTF-16LE");

        String description = "Umlaute \u00e4\u00f6\u00fc\u00df";
        String declaration = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?>";

        assertEquals(description, loadDescription(layout(declaration, description), "ISO-8859-1"));
    }

    @Test
    public void testByteOrderMark() throws Exception {

        AbstractBaseXmlHelper.setFallbackCharset("UTF-16LE");

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(new byte[] { (byte)0xEF, (byte)0xBB, (byte)0xBF });
        bytes.write(layout(null, SPECIAL_DESCRIPTION).getBytes("UTF-8"));

        assertEquals(SPECIAL_DESCRIPTION, XMLRegistryHelper.loadRegistryFromXML(new ByteArrayInputStream(bytes.toByteArray())).getDescription());
    }

    @Test
    public void testEmptyFile() throws Exception {

        assertNotReadable(new byte[0]);
    }

    @Test
    public void testTruncatedFile() throws Exception {

        assertNotReadable(Arrays.copyOf(readBytes(V611), 300));
    }

    private void assertSpecialCharacters(DEditor dEditor) throws Exception {

        assertEquals(SPECIAL_DESCRIPTION, dEditor.getDescription());

        AbstractDWidget[] widgets = dEditor.getWidgets();
        assertEquals(SPECIAL_LABEL_1, widgets[0].getLabel());
        assertEquals(SPECIAL_LABEL_2, widgets[1].getLabel());

        // All other values are those of the layout of iSphere 6.1.1.
        String expected = XmlTestResources.readExpected(V611_EXPECTED);
        expected = replaceOnce(expected, "desc=[iSphere Test]", "desc=[" + esc(SPECIAL_DESCRIPTION) + "]");
        expected = replaceOnce(expected, "label=[Boolean-Label-1]", "label=[" + esc(SPECIAL_LABEL_1) + "]");
        expected = replaceOnce(expected, "label=[Decimal-Label]", "label=[" + esc(SPECIAL_LABEL_2) + "]");

        assertEquals(expected, dump(dEditor));
    }

    private void assertNotReadable(byte[] bytes) throws Exception {

        File file = XmlTestResources.createTempFile("TestDataSpaceEditorXmlFiles", ".dtaspced");
        try {

            OutputStream outputStream = new FileOutputStream(file);
            try {
                outputStream.write(bytes);
            } finally {
                outputStream.close();
            }

            try {
                XMLRegistryHelper.loadRegistryFromXML(file);
                fail("Expected an exception for a file of " + bytes.length + " bytes.");
            } catch (Exception e) {
                // expected
            }

        } finally {
            file.delete();
        }
    }

    private String replaceOnce(String text, String search, String replacement) {

        int index = text.indexOf(search);
        assertTrue("Missing: " + search, index >= 0 && text.indexOf(search, index + 1) < 0);

        return text.substring(0, index) + replacement + text.substring(index + search.length());
    }

    private String layout(String declaration, String description) {

        StringBuilder xml = new StringBuilder();
        if (declaration != null) {
            xml.append(declaration + "\n");
        }
        xml.append("<dialog>\n");
        xml.append("  <name>ENCODING</name>\n");
        xml.append("  <description>" + description.replace("&", "&amp;").replace("<", "&lt;") + "</description>\n");
        xml.append("  <widgets/>\n");
        xml.append("  <referencedBy/>\n");
        xml.append("  <columns>1</columns>\n");
        xml.append("  <key>encoding</key>\n");
        xml.append("  <columnsEqualWidth>false</columnsEqualWidth>\n");
        xml.append("</dialog>\n");

        return xml.toString();
    }

    private String loadDescription(String xml, String charset) throws Exception {

        File file = XmlTestResources.createTempFile("TestDataSpaceEditorXmlFiles", ".dtaspced");
        try {
            Files.write(file.toPath(), xml.getBytes(Charset.forName(charset)));
            return XMLRegistryHelper.loadRegistryFromXML(file).getDescription();
        } finally {
            file.delete();
        }
    }

    private DEditor load(String resourcePath) throws Exception {
        return XMLRegistryHelper.loadRegistryFromXML(XmlTestResources.getFile(resourcePath));
    }

    private byte[] readBytes(String resourcePath) throws Exception {
        return Files.readAllBytes(XmlTestResources.getFile(resourcePath).toPath());
    }

    /**
     * Dump of all fields of a layout, in the format of the expected values
     * (generator: probe F4Expected of the build of plan F4, like F4Probe.text()
     * of the plan).
     */
    private String dump(DEditor dEditor) {

        StringBuilder sb = new StringBuilder();
        sb.append("editor key=" + dEditor.getKey() + " name=[" + esc(dEditor.getName()) + "] desc=[" + esc(dEditor.getDescription()) + "] columns="
            + dEditor.getColumns() + " equalWidth=" + dEditor.isColumnsEqualWidth() + "\n");
        for (AbstractDWidget widget : dEditor.getWidgets()) {
            sb.append("  " + widget.getClass().getSimpleName() + " label=[" + esc(widget.getLabel()) + "] offset=" + widget.getOffset() + " length="
                + widget.getLength() + " seq=" + widget.getSequence() + " span=" + widget.getHorizontalSpan()
                + (widget instanceof DDecimal ? " fraction=" + ((DDecimal)widget).getFraction() : "") + "\n");
        }
        DReferencedObject[] referencedObjects = dEditor.getReferencedObjects();
        Arrays.sort(referencedObjects);
        for (DReferencedObject referencedObject : referencedObjects) {
            sb.append("  ref " + referencedObject.getKey() + " default=" + referencedObject.isDefault() + "\n");
        }

        return sb.toString();
    }

    private String esc(String text) {

        if (text == null) {
            return "<null>";
        }

        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c < 32 || c > 126) {
                sb.append(String.format("\\u%04x", (int)c));
            } else {
                sb.append(c);
            }
        }

        return sb.toString();
    }
}
