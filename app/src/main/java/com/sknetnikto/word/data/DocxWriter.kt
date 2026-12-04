package com.sknetnikto.word.data

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

object DocxWriter {

    private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

    private const val SECTION_PROPS =
        "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>" +
            "<w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\" " +
            "w:header=\"708\" w:footer=\"708\" w:gutter=\"0\"/></w:sectPr>"

    fun save(sourceZip: ZipFile, paragraphs: List<DocParagraph>, output: OutputStream) {
        ZipOutputStream(output.buffered()).use { zipOut ->
            val entries = sourceZip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.name == "word/document.xml") continue
                zipOut.putNextEntry(ZipEntry(entry.name))
                if (!entry.isDirectory) {
                    sourceZip.getInputStream(entry).use { it.copyTo(zipOut) }
                }
                zipOut.closeEntry()
            }
            zipOut.putNextEntry(ZipEntry("word/document.xml"))
            zipOut.write(documentXml(paragraphs).toByteArray(Charsets.UTF_8))
            zipOut.closeEntry()
        }
    }

    fun documentXml(paragraphs: List<DocParagraph>): String {
        val xml = StringBuilder()
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        xml.append("<w:document xmlns:w=\"").append(W_NS).append("\"><w:body>")
        for (paragraph in paragraphs) xml.append(paragraphXml(paragraph))
        xml.append(SECTION_PROPS)
        xml.append("</w:body></w:document>")
        return xml.toString()
    }

    private fun paragraphXml(paragraph: DocParagraph): String {
        val sb = StringBuilder("<w:p>")
        val style = StringBuilder()
        if (paragraph.headingLevel in 1..6) {
            style.append("<w:pStyle w:val=\"Heading").append(paragraph.headingLevel).append("\"/>")
        } else if (paragraph.isListItem) {
            style.append("<w:pStyle w:val=\"ListParagraph\"/>")
        }
        if (paragraph.centered) style.append("<w:jc w:val=\"center\"/>")
        if (style.isNotEmpty()) sb.append("<w:pPr>").append(style).append("</w:pPr>")

        val text = paragraph.plainText
        if (text.isEmpty()) {
            sb.append("</w:p>")
            return sb.toString()
        }

        sb.append("<w:r>").append(runProps(paragraph))
        val lines = text.split('\n')
        for (i in lines.indices) {
            if (i > 0) sb.append("<w:br/>")
            sb.append("<w:t xml:space=\"preserve\">").append(escape(lines[i])).append("</w:t>")
        }
        sb.append("</w:r></w:p>")
        return sb.toString()
    }

    private fun runProps(paragraph: DocParagraph): String {
        val visible = paragraph.runs.filter { it.text.isNotBlank() }
        if (visible.isEmpty()) return ""
        val sb = StringBuilder()
        if (visible.all { it.bold }) sb.append("<w:b/>")
        if (visible.all { it.italic }) sb.append("<w:i/>")
        if (visible.all { it.underline }) sb.append("<w:u w:val=\"single\"/>")
        return if (sb.isEmpty()) "" else "<w:rPr>$sb</w:rPr>"
    }

    private fun escape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
