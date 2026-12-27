package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.EditorScreen
import com.example.ui.theme.TextForgeTheme
import com.example.ui.viewmodel.EditorViewModel

class MainActivity : ComponentActivity() {

    private val editorViewModel: EditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val settings by editorViewModel.settings.collectAsStateWithLifecycle()
            TextForgeTheme(
                themeId = settings.themeId,
                highlighterSchemeId = settings.highlighterSchemeId,
            ) {
                EditorScreen(viewModel = editorViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> {
                val targetUri: Uri? = intent.data
                    ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                    ?: IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (targetUri != null) {
                    editorViewModel.openUri(targetUri)
                }
            }
            Intent.ACTION_SEND -> {
                val streamUri: Uri? = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                if (streamUri != null) {
                    editorViewModel.openUri(streamUri)
                    return
                }
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!sharedText.isNullOrEmpty()) {
                    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.take(40) ?: "shared.txt"
                    editorViewModel.newTab(title = subject, content = sharedText)
                }
            }
        }
    }
}
