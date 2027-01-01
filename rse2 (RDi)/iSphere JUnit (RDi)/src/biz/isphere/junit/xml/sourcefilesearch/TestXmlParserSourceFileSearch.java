/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.xml.sourcefilesearch;

import static org.junit.Assert.assertEquals;

import java.io.File;

import org.junit.After;
import org.junit.Test;

import biz.isphere.core.sourcefilesearch.SearchResultTabFolder;
import biz.isphere.core.sourcefilesearch.xml.SourceFileSearchCallback;
import biz.isphere.core.sourcefilesearch.xml.XMLSearchHelper;
import biz.isphere.core.xml.AbstractBaseXmlHelper;
import biz.isphere.core.xml.XmlParser;
import biz.isphere.junit.xml.XmlTestResources;

/**
 * Reads and writes the results of the Source File Search without XStream.
 * <p>
 * Fixture SourceFileSearchResult-v6.1.1.srcfsr: result of iSphere 6.1.1,
 * written by XStream 1.4.7. Its expected values in
 * SourceFileSearchResult-v6.1.1.expected.txt are its toString(), read by
 * XStream 1.4.7 on Java 8 (IBM J9, RDi 9.6) before XStream was removed.
 * <p>
 * Fixtures with the line "// Gr&uuml;&szlig;e &euro;" in Cp1252, like RDi 9.6
 * and 9.8 on Windows wrote them:
 * SourceFileSearchResult-xstream147-cp1252.srcfsr, written by XStream 1.4.7 on
 * Java 8 (IBM J9) like iSphere before 6.1.2 (no XML declaration), and
 * SourceFileSearchResult-writer612-cp1252.srcfsr, written by the XML writer of
 * iSphere 6.1.2 to 6.3 on Java 11 (Semeru, RDi 9.8), with a declaration without
 * encoding.
 */
public class TestXmlParserSourceFileSearch {

    private static final String PATH = "biz/isphere/junit/xml/sourcefilesearch/";

    private static final String V611 = PATH + "SourceFileSearchResult-v6.1.1.srcfsr";
    private static final String V611_EXPECTED = PATH + "SourceFileSearchResult-v6.1.1.expected.txt";
    private static final String XSTREAM_CP1252 = PATH + "SourceFileSearchResult-xstream147-cp1252.srcfsr";
    private static final String WRITER612_CP1252 = PATH + "SourceFileSearchResult-writer612-cp1252.srcfsr";

    private static final String LINE = "// Gr\u00fc\u00dfe \u20ac";

    @After
    public void resetFallbackCharset() {
        AbstractBaseXmlHelper.setFallbackCharset(null);
    }

    @Test
    public void testXmlParser() throws Exception {

        String expected = XmlTestResources.readExpected(V611_EXPECTED);

        SearchResultTabFolder searchResult = parse(XmlTestResources.getFile(V611));
        assertEquals(expected, searchResult.toString());

        File file = XmlTestResources.createTempFile("TestXmlParserSourceFileSearch", ".srcfsr");
        try {
            XMLSearchHelper.saveSearchResultToXML(file, searchResult);
            assertEquals(expected, parse(file).toString());
        } finally {
            file.delete();
        }
    }

    @Test
    public void testResultOfXStreamInCp1252() throws Exception {

        AbstractBaseXmlHelper.setFallbackCharset("windows-1252");

        SearchResultTabFolder searchResult = parse(XmlTestResources.getFile(XSTREAM_CP1252));
        assertEquals(LINE, searchResult.getTabs()[0].getSearchResult()[0].getStatements()[0].getLine());
    }

    @Test
    public void testResultOfWriter612InCp1252() throws Exception {

        AbstractBaseXmlHelper.setFallbackCharset("windows-1252");

        SearchResultTabFolder searchResult = parse(XmlTestResources.getFile(WRITER612_CP1252));
        assertEquals(LINE, searchResult.getTabs()[0].getSearchResult()[0].getStatements()[0].getLine());
    }

    private SearchResultTabFolder parse(File file) throws Exception {
        return (SearchResultTabFolder)new XmlParser().parse(file, new SourceFileSearchCallback(), new SearchResultTabFolder());
    }
}
