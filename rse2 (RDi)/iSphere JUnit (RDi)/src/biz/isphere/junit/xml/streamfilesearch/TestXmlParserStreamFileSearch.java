/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.junit.xml.streamfilesearch;

import static org.junit.Assert.assertEquals;

import java.io.File;

import org.junit.Test;

import biz.isphere.core.streamfilesearch.SearchResultTabFolder;
import biz.isphere.core.streamfilesearch.xml.StreamFileSearchCallback;
import biz.isphere.core.streamfilesearch.xml.XMLSearchHelper;
import biz.isphere.core.xml.XmlParser;
import biz.isphere.junit.xml.XmlTestResources;

/**
 * Reads and writes the results of the Stream File Search without XStream.
 * <p>
 * Fixture StreamFileSearchResult-v6.1.1.stmfsr: result of iSphere 6.1.1,
 * written by XStream 1.4.7. Its expected values in
 * StreamFileSearchResult-v6.1.1.expected.txt are its toString(), read by
 * XStream 1.4.7 on Java 8 (IBM J9, RDi 9.6) before XStream was removed.
 */
public class TestXmlParserStreamFileSearch {

    private static final String PATH = "biz/isphere/junit/xml/streamfilesearch/";

    private static final String V611 = PATH + "StreamFileSearchResult-v6.1.1.stmfsr";
    private static final String V611_EXPECTED = PATH + "StreamFileSearchResult-v6.1.1.expected.txt";

    @Test
    public void testXmlParser() throws Exception {

        String expected = XmlTestResources.readExpected(V611_EXPECTED);

        SearchResultTabFolder searchResult = parse(XmlTestResources.getFile(V611));
        assertEquals(expected, searchResult.toString());

        File file = XmlTestResources.createTempFile("TestXmlParserStreamFileSearch", ".stmfsr");
        try {
            XMLSearchHelper.saveSearchResultToXML(file, searchResult);
            assertEquals(expected, parse(file).toString());
        } finally {
            file.delete();
        }
    }

    private SearchResultTabFolder parse(File file) throws Exception {
        return (SearchResultTabFolder)new XmlParser().parse(file, new StreamFileSearchCallback(), new SearchResultTabFolder());
    }
}
