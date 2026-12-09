package uz.ozkey.app.tools

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dagger.hilt.android.AndroidEntryPoint
import java.io.IOException
import uz.ozkey.app.R
import uz.ozkey.core.design.OzkeyTheme
import uz.ozkey.core.model.CodeSnippet
import uz.ozkey.core.model.Profile

@AndroidEntryPoint
class ToolsActivity : ComponentActivity() {
    private val viewModel: ToolsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OzkeyTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Clipboard()
                        Profiles()
                        Dictionary()
                        Snippets()
                    }
                }
            }
        }
    }

    @Composable
    private fun Clipboard() {
        val on by viewModel.clipboardHistory.collectAsState(false)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.clipboard_history), Modifier.weight(1f))
            Switch(checked = on, onCheckedChange = { viewModel.setClipboardHistory(it) })
        }
        OutlinedButton(onClick = { viewModel.clearClipboard() }) { Text(stringResource(R.string.clear_history)) }
    }

    @Composable
    private fun Profiles() {
        val profiles by viewModel.profiles.collectAsState(emptyList())
        var name by remember { mutableStateOf("") }
        var words by remember { mutableStateOf("") }
        Text(stringResource(R.string.profiles), style = MaterialTheme.typography.titleLarge)
        profiles.forEach { profile ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(profile.name, Modifier.weight(1f))
                if (!profile.builtin) TextButton(onClick = { viewModel.delete(profile) }) { Text("✕") }
            }
        }
        Field(name, R.string.profile_name) { name = it }
        Field(words, R.string.profile_words) { words = it }
        Button(
            enabled = name.isNotBlank(),
            onClick = {
                val keys = words.split(' ').filter { it.isNotEmpty() }.take(12)
                viewModel.create(Profile(name = name.trim(), language = name.trim().lowercase(), autoPairing = true, quickKeys = keys))
                name = ""
                words = ""
            },
        ) { Text(stringResource(R.string.add)) }
    }

    @Composable
    private fun Dictionary() {
        val words by viewModel.words.collectAsState(emptyList())
        var expanded by remember { mutableStateOf(false) }
        Text(stringResource(R.string.personal_words, words.size), style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { expanded = !expanded }) { Text(stringResource(R.string.show)) }
            OutlinedButton(onClick = { viewModel.clearWords() }) { Text(stringResource(R.string.clear_history)) }
        }
        if (expanded) {
            words.take(200).forEach { word ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${word.word}  ×${word.frequency}", Modifier.weight(1f))
                    TextButton(onClick = { viewModel.deleteWord(word.id) }) { Text("✕") }
                }
            }
        }
    }

    @Composable
    private fun Snippets() {
        val query by viewModel.query.collectAsState()
        val snippets by viewModel.snippets.collectAsState(emptyList())
        var editing by remember { mutableStateOf<CodeSnippet?>(null) }
        val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            try {
                uri?.let { contentResolver.openInputStream(it) }?.use { input ->
                    // Bounded read: one byte over the limit is enough to be rejected.
                    val bytes = ByteArray(500_001)
                    var length = 0
                    while (length < bytes.size) {
                        val n = input.read(bytes, length, bytes.size - length)
                        if (n < 0) break
                        length += n
                    }
                    viewModel.import(String(bytes, 0, length))
                }
            } catch (e: IOException) {
                // Nothing is imported from an unreadable file.
            }
        }
        val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let { contentResolver.openOutputStream(it, "wt") }?.writer()?.use { it.write(viewModel.export(snippets)) }
        }
        Text(stringResource(R.string.snippets), style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { editing = CodeSnippet(title = "", content = "", language = "python") }) {
                Text(stringResource(R.string.add))
            }
            OutlinedButton(onClick = { open.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.import_file)) }
            OutlinedButton(onClick = { create.launch("ozkey-snippets.json") }) { Text(stringResource(R.string.export_file)) }
        }
        editing?.let { s ->
            Field(s.title, R.string.title) { editing = s.copy(title = it.take(80)) }
            Field(s.content, R.string.content, single = false) { editing = s.copy(content = it.take(10_000)) }
            Field(s.language, R.string.language) { editing = s.copy(language = it.take(20)) }
            Field(s.category, R.string.category) { editing = s.copy(category = it.take(40)) }
            Field(s.trigger.orEmpty(), R.string.trigger) { editing = s.copy(trigger = it.take(30)) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = s.favorite, onCheckedChange = { editing = s.copy(favorite = it) })
                Text(stringResource(R.string.favorite))
                Button(
                    enabled = s.title.isNotBlank() && s.content.isNotEmpty(),
                    onClick = { viewModel.save(s); editing = null },
                ) { Text(stringResource(R.string.save)) }
                if (s.id != 0L) {
                    TextButton(onClick = { viewModel.delete(s); editing = null }) { Text(stringResource(R.string.delete_key)) }
                }
            }
        }
        Field(query, R.string.search) { viewModel.query.value = it }
        snippets.forEach { s ->
            Text(
                (if (s.favorite) "★ " else "") + "${s.title}  (${s.language})",
                Modifier.fillMaxWidth().clickable { editing = s }.padding(vertical = 10.dp),
            )
        }
    }

    @Composable
    private fun Field(value: String, label: Int, single: Boolean = true, onChange: (String) -> Unit) {
        OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(stringResource(label)) }, singleLine = single)
    }
}
