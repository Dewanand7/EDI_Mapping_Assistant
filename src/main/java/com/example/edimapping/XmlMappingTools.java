package com.example.edimapping;

import org.w3c.dom.Document;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Source;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.io.StringWriter;

public final class XmlMappingTools {
    private XmlMappingTools() {
    }

    public static String xpath(String xml, String expression) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            Document document = factory.newDocumentBuilder()
                    .parse(new InputSource(new StringReader(xml)));
            Object value = XPathFactory.newInstance()
                    .newXPath()
                    .evaluate(expression, document, XPathConstants.STRING);
            return value == null ? "" : value.toString();
        } catch (Exception exception) {
            throw new IllegalArgumentException("Unable to evaluate XPath: " + expression, exception);
        }
    }

    public static String xslt(String xml, String xslt) {
        try {
            Source xmlSource = new StreamSource(new StringReader(xml));
            Source xsltSource = new StreamSource(new StringReader(xslt));
            StringWriter output = new StringWriter();
            TransformerFactory.newInstance()
                    .newTransformer(xsltSource)
                    .transform(xmlSource, new StreamResult(output));
            return output.toString();
        } catch (Exception exception) {
            throw new IllegalArgumentException("Unable to apply XSLT transformation", exception);
        }
    }
}
