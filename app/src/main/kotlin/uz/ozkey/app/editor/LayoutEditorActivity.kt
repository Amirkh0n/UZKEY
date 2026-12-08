package uz.ozkey.app.editor

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uz.ozkey.core.design.OzkeyTheme
import uz.ozkey.core.model.LayoutValidator

@AndroidEntryPoint
class LayoutEditorActivity : ComponentActivity() {
    private val viewModel: LayoutEditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OzkeyTheme {
                Surface(Modifier.fillMaxSize()) {
                    val state by viewModel.state.collectAsState()
                    // The system file picker grants access to one file, so no storage permission is needed.
                    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
                        it?.let(::read)
                    }
                    val create = rememberLauncherForActivityResult(
                        ActivityResultContracts.CreateDocument("application/json"),
                    ) { it?.let(::write) }
                    LayoutEditorScreen(
                        state = state,
                        viewModel = viewModel,
                        onImport = { open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                        onExport = { create.launch("ozkey-${state.layout.layer.name.lowercase()}.json") },
                    )
                }
            }
        }
    }

    private fun read(uri: Uri) = io {
        // Read no more than the limit, whatever size the file claims to be.
        val buffer = CharArray(LayoutValidator.MAX_FILE_CHARS + 1)
        var length = 0
        contentResolver.openInputStream(uri)?.reader()?.use { reader ->
            while (length < buffer.size) {
                val n = reader.read(buffer, length, buffer.size - length)
                if (n < 0) break
                length += n
            }
        }
        val text = String(buffer, 0, length)
        withContext(Dispatchers.Main) { viewModel.import(text) }
    }

    private fun write(uri: Uri) = io {
        contentResolver.openOutputStream(uri, "wt")?.writer()?.use { it.write(viewModel.export()) }
    }

    private fun io(block: suspend () -> Unit) = lifecycleScope.launch(Dispatchers.IO) {
        try {
            block()
        } catch (e: IOException) {
            viewModel.fail("file")
        } catch (e: SecurityException) {
            viewModel.fail("access")
        }
    }
}
