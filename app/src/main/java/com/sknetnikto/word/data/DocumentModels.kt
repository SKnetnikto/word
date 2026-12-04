package com.sknetnikto.word.data

import android.net.Uri

data class TextRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false
)

data class DocParagraph(
    val runs: List<TextRun>,
    val headingLevel: Int = 0,
    val isListItem: Boolean = false,
    val centered: Boolean = false
) {
    val plainText: String
        get() = runs.joinToString("") { it.text }
}

enum class DocType { DOCX, DOC, TEXT }

data class OpenedDocument(
    val uri: Uri,
    val name: String,
    val type: DocType,
    val paragraphs: List<DocParagraph>
)

class DocumentFormatException(message: String) : Exception(message)
