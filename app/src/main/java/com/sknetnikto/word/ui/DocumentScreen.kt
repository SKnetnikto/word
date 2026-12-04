package com.sknetnikto.word.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.sknetnikto.word.data.DocParagraph
import com.sknetnikto.word.data.OpenedDocument

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentScreen(
    state: DocumentUiState,
    onBack: () -> Unit,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onSave: () -> Unit,
    onDraftChange: (String) -> Unit,
    onDismissError: () -> Unit
) {
    val doc = state.doc
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        doc?.name ?: "",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    if (doc != null) {
                        if (state.editing) {
                            IconButton(onClick = onCancelEdit, enabled = !state.saving) {
                                Icon(Icons.Default.Close, contentDescription = "Отмена")
                            }
                            IconButton(onClick = onSave, enabled = state.dirty && !state.saving) {
                                if (state.saving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.Save, contentDescription = "Сохранить")
                                }
                            }
                        } else {
                            IconButton(onClick = onStartEdit) {
                                Icon(Icons.Default.Edit, contentDescription = "Редактировать")
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                doc != null && state.editing -> {
                    EditContent(state, Modifier.fillMaxSize(), onDraftChange)
                }
                doc != null -> {
                    ViewContent(doc, state.paragraphs, Modifier.fillMaxSize())
                }
            }
        }
    }

    if (state.error != null) {
        AlertDialog(
            onDismissRequest = onDismissError,
            title = { Text("Ошибка") },
            text = { Text(state.error) },
            confirmButton = {
                TextButton(onClick = onDismissError) { Text("ОК") }
            }
        )
    }
}

@Composable
private fun ViewContent(
    doc: OpenedDocument,
    paragraphs: List<DocParagraph>,
    modifier: Modifier = Modifier
) {
    SelectionContainer {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(paragraphs) { _, paragraph ->
                ParagraphView(paragraph)
            }
        }
    }
}

@Composable
private fun ParagraphView(paragraph: DocParagraph) {
    if (paragraph.plainText.isEmpty()) {
        Spacer(Modifier.height(10.dp))
        return
    }
    val style = when {
        paragraph.headingLevel == 1 -> MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
        paragraph.headingLevel == 2 -> MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
        paragraph.headingLevel >= 3 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
        else -> MaterialTheme.typography.bodyLarge
    }
    val bulletPrefix = if (paragraph.isListItem && paragraph.headingLevel == 0) "•  " else ""
    val text = buildAnnotatedString {
        if (bulletPrefix.isNotEmpty()) append(bulletPrefix)
        for (run in paragraph.runs) {
            withStyle(
                SpanStyle(
                    fontWeight = if (run.bold) FontWeight.Bold else null,
                    fontStyle = if (run.italic) FontStyle.Italic else null,
                    textDecoration = if (run.underline) TextDecoration.Underline else null
                )
            ) {
                append(run.text)
            }
        }
    }
    Text(
        text = text,
        style = style,
        textAlign = if (paragraph.centered) TextAlign.Center else TextAlign.Unspecified,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .then(
                if (bulletPrefix.isNotEmpty()) Modifier.padding(start = 16.dp) else Modifier
            )
    )
}

@Composable
private fun EditContent(
    state: DocumentUiState,
    modifier: Modifier = Modifier,
    onDraftChange: (String) -> Unit
) {
    Column(modifier.imePadding()) {
        Text(
            "Каждая строка — отдельный абзац документа. Форматирование абзаца (заголовок, список, выравнивание) сохраняется.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        OutlinedTextField(
            value = state.draft ?: "",
            onValueChange = onDraftChange,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            placeholder = { Text("Текст документа…") },
            shape = RoundedCornerShape(16.dp)
        )
    }
}
