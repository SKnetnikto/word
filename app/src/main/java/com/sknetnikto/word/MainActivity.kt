package com.sknetnikto.word

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sknetnikto.word.data.RecentStore
import com.sknetnikto.word.ui.DocumentScreen
import com.sknetnikto.word.ui.DocumentViewModel
import com.sknetnikto.word.ui.HomeScreen
import com.sknetnikto.word.ui.theme.WordTheme

private const val DOCX_MIME = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
private const val DOC_MIME = "application/msword"

class MainActivity : ComponentActivity() {

    private val viewModel: DocumentViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val viewIntentUri = intent?.data
        setContent {
            WordTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    WordApp(viewModel, viewIntentUri)
                }
            }
        }
    }
}

@Composable
private fun WordApp(viewModel: DocumentViewModel, viewIntentUri: Uri?) {
    val context = LocalContext.current
    val state = viewModel.state
    var recentsVersion by remember { mutableIntStateOf(0) }
    val onHome = state.doc == null && !state.loading
    val recents = remember(onHome, recentsVersion) {
        if (onHome) RecentStore.read(context) else emptyList()
    }

    LaunchedEffect(viewIntentUri) {
        viewIntentUri?.let { viewModel.open(it) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.open(uri)
    }

    BackHandler(enabled = state.editing) { viewModel.cancelEditing() }
    BackHandler(enabled = state.doc != null && !state.editing) { viewModel.close() }

    if (onHome) {
        HomeScreen(
            recents = recents,
            onOpenRecent = { entry -> viewModel.open(Uri.parse(entry.uri)) },
            onPickFile = {
                picker.launch(
                    arrayOf(
                        DOCX_MIME,
                        DOC_MIME,
                        "text/*",
                        "application/rtf",
                        "application/octet-stream"
                    )
                )
            },
            onRemoveRecent = { entry ->
                viewModel.removeRecent(entry.uri)
                recentsVersion++
            }
        )
    } else {
        DocumentScreen(
            state = state,
            onBack = { viewModel.close() },
            onStartEdit = { viewModel.startEditing() },
            onCancelEdit = { viewModel.cancelEditing() },
            onSave = { viewModel.save() },
            onDraftChange = { viewModel.onDraftChange(it) },
            onDismissError = { viewModel.dismissError() }
        )
    }
}
