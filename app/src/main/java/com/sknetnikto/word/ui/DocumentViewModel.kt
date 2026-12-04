package com.sknetnikto.word.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sknetnikto.word.data.DocParagraph
import com.sknetnikto.word.data.DocumentRepository
import com.sknetnikto.word.data.OpenedDocument
import com.sknetnikto.word.data.RecentStore
import com.sknetnikto.word.data.TextRun
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DocumentUiState(
    val doc: OpenedDocument? = null,
    val paragraphs: List<DocParagraph> = emptyList(),
    val draft: String? = null,
    val loading: Boolean = false,
    val editing: Boolean = false,
    val saving: Boolean = false,
    val dirty: Boolean = false,
    val error: String? = null
)

class DocumentViewModel(app: Application) : AndroidViewModel(app) {

    var state by mutableStateOf(DocumentUiState())
        private set

    fun open(uri: Uri) {
        if (state.loading) return
        state = DocumentUiState(loading = true)
        tryPersistPermission(uri)
        viewModelScope.launch {
            try {
                val doc = withContext(Dispatchers.IO) {
                    DocumentRepository.load(getApplication(), uri)
                }
                RecentStore.add(getApplication(), uri.toString(), doc.name)
                state = DocumentUiState(doc = doc, paragraphs = doc.paragraphs)
            } catch (e: Exception) {
                state = DocumentUiState(error = e.message ?: "Не удалось открыть файл")
            }
        }
    }

    fun close() {
        state = DocumentUiState()
    }

    fun startEditing() {
        val doc = state.doc ?: return
        state = state.copy(
            editing = true,
            draft = doc.paragraphs.joinToString("\n") { it.plainText }
        )
    }

    fun cancelEditing() {
        state = state.copy(editing = false, draft = null, dirty = false)
    }

    fun onDraftChange(text: String) {
        val original = state.doc?.paragraphs?.joinToString("\n") { it.plainText } ?: ""
        state = state.copy(draft = text, dirty = text != original)
    }

    fun save() {
        val doc = state.doc ?: return
        val draft = state.draft ?: return
        if (state.saving) return
        val merged = merge(doc.paragraphs, draft)
        val updated = doc.copy(paragraphs = merged)
        state = state.copy(saving = true, paragraphs = merged)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    DocumentRepository.save(getApplication(), updated, merged)
                }
                RecentStore.add(getApplication(), updated.uri.toString(), updated.name)
                state = DocumentUiState(doc = updated, paragraphs = merged)
            } catch (e: Exception) {
                state = state.copy(saving = false, error = e.message ?: "Не удалось сохранить файл")
            }
        }
    }

    fun removeRecent(uri: String) {
        RecentStore.remove(getApplication(), uri)
    }

    fun dismissError() {
        state = state.copy(error = null)
    }

    private fun tryPersistPermission(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
        }
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (_: SecurityException) {
        }
    }

    private fun merge(original: List<DocParagraph>, draft: String): List<DocParagraph> {
        return draft.split('\n').mapIndexed { index, line ->
            val old = original.getOrNull(index)
            when {
                old == null -> DocParagraph(listOf(TextRun(line)))
                line == old.plainText -> old
                else -> {
                    val visible = old.runs.filter { it.text.isNotBlank() }
                    val bold = visible.isNotEmpty() && visible.all { it.bold }
                    val italic = visible.isNotEmpty() && visible.all { it.italic }
                    val underline = visible.isNotEmpty() && visible.all { it.underline }
                    DocParagraph(
                        listOf(TextRun(line, bold, italic, underline)),
                        old.headingLevel,
                        old.isListItem,
                        old.centered
                    )
                }
            }
        }
    }
}
