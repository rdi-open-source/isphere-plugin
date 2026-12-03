/*******************************************************************************
 * Copyright (c) 2012-2026 iSphere Project Owners
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package biz.isphere.core.helpbuilder.junit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.io.FileUtils;
import org.junit.Test;

import biz.isphere.core.helpbuilder.HelpBuilder;
import biz.isphere.core.helpbuilder.configuration.Configuration;
import biz.isphere.core.helpbuilder.model.Toc;
import biz.isphere.core.helpbuilder.model.Topic;

public class TestHelpBuilder {

    /**
     * End of a line inside the JavaScript string of menu.js.
     */
    private static final String NL = "\\\n";

    @Test
    public void testMenuStartsWithTheLabelOfTheToc() {

        Topic installation = new Topic("Installation", "html/install.html");
        installation.addTopics(new Topic[] { new Topic("SWTBot", "html/swtbot.html") });

        Toc toc = new Toc("iAgentBridge");
        toc.setTopics(Arrays.asList(new Topic("Introduction", "html/intro.html"), installation));

        StringBuilder expected = new StringBuilder();
        expected.append("// ---------------------------------------------------------- //\n");
        expected.append("//  http://www.dynamicdrive.com/dynamicindex1/navigate1.htm   //\n");
        expected.append("// ---------------------------------------------------------- //\n");
        expected.append("document.write('\\<ul id=\"treemenu\" class=\"treeview\">" + NL);
        expected.append("  <li><span>iAgentBridge</span>" + NL);
        expected.append("  <ul rel=\"open\">" + NL);
        expected.append("    <li><a href=\"../html/intro.html\" target=\"content\" style=\"text-decoration:none\">Introduction</a></li>" + NL);
        expected.append("    <li><a href=\"../html/install.html\" target=\"content\" style=\"text-decoration:none\">Installation</a>" + NL);
        expected.append("    <ul>" + NL);
        expected.append("      <li><a href=\"../html/swtbot.html\" target=\"content\" style=\"text-decoration:none\">SWTBot</a></li>" + NL);
        expected.append("    </ul>" + NL);
        expected.append("    </li>" + NL);
        expected.append("  </ul>" + NL);
        expected.append("  </li>" + NL);
        expected.append("</ul>" + NL);
        expected.append("');");

        assertEquals(expected.toString(), new HelpBuilder().generateHtml(new Toc[] { toc }, "treemenu"));
    }

    @Test
    public void testTreeMenuShowsWhetherAChapterIsOpen() throws Exception {

        File assets = new File(Configuration.getInstance().getHelpBuilderDirectory(), "build/templates/upload/assets");
        String script = FileUtils.readFileToString(new File(assets, "simpletreemenu.js"), "UTF-8");
        String styles = FileUtils.readFileToString(new File(assets, "simpletree.css"), "UTF-8");

        String closed = getImage(script, "closefolder");
        String open = getImage(script, "openfolder");

        assertFalse("Open and closed chapters must not look the same: " + closed, closed.equals(open));
        assertTrue("Image of a closed chapter not found: " + closed, new File(assets, closed).isFile());
        assertTrue("Image of an open chapter not found: " + open, new File(assets, open).isFile());
        assertTrue("A chapter must start with the image of a closed chapter: " + closed, styles.contains("url(" + closed + ")"));
    }

    private String getImage(String script, String variable) {

        Matcher matcher = Pattern.compile("ddtreemenu\\." + variable + "=\"([^\"]+)\"").matcher(script);
        assertTrue("Variable not found: " + variable, matcher.find());

        return matcher.group(1);
    }
}
