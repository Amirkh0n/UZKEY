package uz.ozkey.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch
import uz.ozkey.app.appearance.AppearanceActivity
import uz.ozkey.app.editor.LayoutEditorActivity
import uz.ozkey.app.tools.ToolsActivity
import uz.ozkey.core.design.OzkeyTheme
import uz.ozkey.core.model.DictionaryRepository
import uz.ozkey.core.model.KeyboardSettings
import uz.ozkey.core.model.SettingsRepository
import uz.ozkey.core.model.TabMode

/** Setup screen: enable the keyboard, select it, try it. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var repository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OzkeyTheme {
                Surface(Modifier.fillMaxSize()) {
                    val settings by repository.settings.collectAsState(KeyboardSettings())
                    val scope = rememberCoroutineScope()
                    var text by remember { mutableStateOf("") }
                    Column(
                        modifier = Modifier.safeDrawingPadding().imePadding()
                            .verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painterResource(R.mipmap.ic_launcher_art),
                                contentDescription = null,
                                modifier = Modifier.padding(end = 12.dp).size(64.dp).clip(RoundedCornerShape(16.dp)),
                            )
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
                        }
                        Button(onClick = { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }) {
                            Text(stringResource(R.string.enable_keyboard))
                        }
                        Button(onClick = { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }) {
                            Text(stringResource(R.string.select_keyboard))
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.developer_row), Modifier.weight(1f))
                            Switch(
                                checked = settings.developerMode,
                                onCheckedChange = { on -> scope.launch { repository.update { it.copy(developerMode = on) } } },
                            )
                        }
                        Button(onClick = { startActivity(Intent(this@MainActivity, LayoutEditorActivity::class.java)) }) {
                            Text(stringResource(R.string.layout_editor))
                        }
                        Button(onClick = { startActivity(Intent(this@MainActivity, AppearanceActivity::class.java)) }) {
                            Text(stringResource(R.string.appearance))
                        }
                        Button(onClick = { startActivity(Intent(this@MainActivity, ToolsActivity::class.java)) }) {
                            Text(stringResource(R.string.tools))
                        }
                        Text(stringResource(R.string.typing_language))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DictionaryRepository.LANGUAGES.forEach { language ->
                                FilterChip(
                                    selected = settings.activeLanguage == language,
                                    onClick = { scope.launch { repository.update { it.copy(activeLanguage = language) } } },
                                    label = { Text(language.uppercase()) },
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.autocorrect), Modifier.weight(1f))
                            Switch(
                                checked = settings.autocorrect,
                                onCheckedChange = { on -> scope.launch { repository.update { it.copy(autocorrect = on) } } },
                            )
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.auto_capitalize), Modifier.weight(1f))
                            Switch(
                                checked = settings.autoCapitalize,
                                onCheckedChange = { on -> scope.launch { repository.update { it.copy(autoCapitalize = on) } } },
                            )
                        }
                        listOf(
                            Triple(R.string.swipe_typing, settings.swipeTyping) { on: Boolean ->
                                scope.launch { repository.update { it.copy(swipeTyping = on) } }
                                Unit
                            },
                            Triple(R.string.app_profiles, settings.appProfiles) { on: Boolean ->
                                scope.launch { repository.update { it.copy(appProfiles = on) } }
                                Unit
                            },
                        ).forEach { (label, checked, change) ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(label), Modifier.weight(1f))
                                Switch(checked = checked, onCheckedChange = change)
                            }
                        }
                        Text(stringResource(R.string.tab_mode))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TabMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.tabMode == mode,
                                    onClick = { scope.launch { repository.update { it.copy(tabMode = mode) } } },
                                    label = { Text(stringResource(tabModeLabel(mode))) },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            label = { Text(stringResource(R.string.try_here)) },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                        )
                        Text(stringResource(R.string.about), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

private fun tabModeLabel(mode: TabMode) = when (mode) {
    TabMode.LITERAL -> R.string.tab_literal
    TabMode.INDENT -> R.string.tab_indent
    TabMode.NEXT_FIELD -> R.string.tab_next
}
