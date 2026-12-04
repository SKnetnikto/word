package com.sknetnikto.word.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.zip.ZipFile

object DocumentRepository {

    fun detectType(fileName: String): DocType = when {
        fileName.endsWith(".docx", ignoreCase = true) -> DocType.DOCX
        fileName.endsWith(".doc", ignoreCase = true) -> DocType.DOC
        else -> DocType.TEXT
    }

    fun queryName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) {
                val name = cursor.getString(index)
                if (!name.isNullOrBlank()) return name
            }
        }
        return uri.lastPathSegment
    }

    fun load(context: Context, uri: Uri): OpenedDocument {
        val name = queryName(context, uri) ?: "document"
        val type = detectType(name)
        val paragraphs: List<DocParagraph> = when (type) {
            DocType.DOCX -> loadDocx(context, uri)
            DocType.DOC -> throw DocumentFormatException(
                "Старый формат .doc пока не поддерживается. Сохраните файл как .docx — он откроется полностью."
            )
            DocType.TEXT -> loadText(context, uri)
        }
        return OpenedDocument(uri, name, type, paragraphs)
    }

    fun save(context: Context, doc: OpenedDocument, paragraphs: List<DocParagraph>) {
        when (doc.type) {
            DocType.DOCX -> saveDocx(context, doc.uri, paragraphs)
            DocType.TEXT -> {
                val output = context.contentResolver.openOutputStream(doc.uri, "wt")
                    ?: throw DocumentFormatException("Не удалось записать файл")
                output.use { out ->
                    out.write(paragraphs.joinToString("\n") { it.plainText }.toByteArray(Charsets.UTF_8))
                }
            }
            DocType.DOC -> throw DocumentFormatException("Этот формат нельзя сохранить")
        }
    }

    private fun loadDocx(context: Context, uri: Uri): List<DocParagraph> {
        val cacheFile = copyToCache(context, uri)
        try {
            ZipFile(cacheFile).use { zip -> return DocxParser.parse(zip) }
        } catch (e: DocumentFormatException) {
            throw e
        } catch (e: Exception) {
            throw DocumentFormatException("Не удалось открыть файл как документ Word (.docx)")
        } finally {
            cacheFile.delete()
        }
    }

    private fun loadText(context: Context, uri: Uri): List<DocParagraph> {
        val text = context.contentResolver.openInputStream(uri)?.use {
            it.readBytes().toString(Charsets.UTF_8)
        } ?: ""
        return text.split('\n').map { line ->
            DocParagraph(listOf(TextRun(line.trimEnd('\r'))))
        }
    }

    private fun saveDocx(context: Context, uri: Uri, paragraphs: List<DocParagraph>) {
        val source = copyToCache(context, uri)
        val target = File(context.cacheDir, "save-${System.nanoTime()}.docx")
        try {
            ZipFile(source).use { zip ->
                target.outputStream().use { out ->
                    DocxWriter.save(zip, paragraphs, out)
                }
            }
            val output = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw DocumentFormatException("Не удалось записать файл")
            output.use { out -> target.inputStream().use { it.copyTo(out) } }
        } finally {
            source.delete()
            target.delete()
        }
    }

    private fun copyToCache(context: Context, uri: Uri): File {
        val file = File(context.cacheDir, "doc-${System.nanoTime()}.bin")
        val input = context.contentResolver.openInputStream(uri)
            ?: throw DocumentFormatException("Файл недоступен для чтения")
        input.use { stream ->
            file.outputStream().use { output -> stream.copyTo(output) }
        }
        return file
    }
}
