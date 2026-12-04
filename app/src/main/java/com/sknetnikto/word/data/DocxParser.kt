package com.sknetnikto.word.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.util.zip.ZipFile

object DocxParser {

    private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

    fun parse(zip: ZipFile): List<DocParagraph> {
        val entry = zip.getEntry("word/document.xml") ?: return emptyList()
        val parser = Xml.newPullParser()
        zip.getInputStream(entry).use { input ->
            parser.setInput(input, null)
            return parseDocument(parser)
        }
    }

    private fun parseDocument(parser: XmlPullParser): List<DocParagraph> {
        val paragraphs = mutableListOf<DocParagraph>()
        val runs = mutableListOf<TextRun>()
        var runText = StringBuilder()
        var inRun = false
        var inText = false
        var bold = false
        var italic = false
        var underline = false
        var headingLevel = 0
        var listItem = false
        var centered = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.localName) {
                    "p" -> {
                        runs.clear()
                        headingLevel = 0
                        listItem = false
                        centered = false
                    }
                    "pStyle" -> {
                        val value = attr(parser, "val")
                        val match = Regex("[Hh]eading([1-6])").find(value)
                        if (match != null) headingLevel = match.groupValues[1].toInt()
                        if (value.equals("ListParagraph", ignoreCase = true)) listItem = true
                    }
                    "numPr" -> listItem = true
                    "jc" -> if (attr(parser, "val").equals("center", ignoreCase = true)) centered = true
                    "r" -> {
                        inRun = true
                        runText = StringBuilder()
                        bold = false
                        italic = false
                        underline = false
                    }
                    "b" -> if (inRun) bold = flag(parser)
                    "i" -> if (inRun) italic = flag(parser)
                    "u" -> if (inRun) underline = !attr(parser, "val").equals("none", ignoreCase = true)
                    "t" -> inText = true
                    "tab" -> if (inRun) runText.append('\t')
                    "br", "cr" -> if (inRun) runText.append('\n')
                }
                XmlPullParser.TEXT -> if (inText) runText.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.localName) {
                    "t" -> inText = false
                    "r" -> {
                        if (runText.isNotEmpty()) {
                            runs.add(TextRun(runText.toString(), bold, italic, underline))
                        }
                        inRun = false
                    }
                    "p" -> paragraphs.add(DocParagraph(runs.toList(), headingLevel, listItem, centered))
                }
            }
            event = parser.next()
        }
        return paragraphs
    }

    private fun attr(parser: XmlPullParser, name: String): String =
        parser.getAttributeValue(W_NS, name)
            ?: parser.getAttributeValue(null, name)
            ?: ""

    private fun flag(parser: XmlPullParser): Boolean {
        val value = attr(parser, "val")
        return value.isEmpty() ||
            (!value.equals("false", ignoreCase = true) && value != "0" && !value.equals("off", ignoreCase = true))
    }
}
