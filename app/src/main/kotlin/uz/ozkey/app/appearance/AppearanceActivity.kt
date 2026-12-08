package uz.ozkey.app.appearance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dagger.hilt.android.AndroidEntryPoint
import kotlin.math.roundToInt
import uz.ozkey.app.R
import uz.ozkey.core.design.OzkeyTheme
import uz.ozkey.core.model.KeyFont
import uz.ozkey.core.model.KeyboardSettings
import uz.ozkey.core.model.KeyboardTheme
import uz.ozkey.core.model.OneHandMode
import uz.ozkey.keyboard.engine.InputPolicy
import uz.ozkey.keyboard.engine.KeyboardState
import uz.ozkey.keyboard.service.KeyboardStyle
import uz.ozkey.keyboard.service.KeyboardView

@AndroidEntryPoint
class AppearanceActivity : ComponentActivity() {
    private val viewModel: AppearanceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OzkeyTheme {
                Surface(Modifier.fillMaxSize()) {
                    val state by viewModel.state.collectAsState()
                    state?.let { Screen(it) }
                }
            }
        }
    }

    @Composable
    private fun Screen(state: AppearanceState) {
        val s = state.settings
        val configuration = LocalConfiguration.current
        Column(Modifier.safeDrawingPadding().imePadding()) {
            // The preview is the real keyboard view, so it cannot differ from what gets typed on.
            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = { context ->
                    KeyboardView(context, viewModel.previewLayouts, onKey = {}, onPress = {}).apply {
                        this.state = KeyboardState(policy = InputPolicy.RESTRICTED.copy(developerModeAllowed = true))
                    }
                },
                update = { it.style = KeyboardStyle.from(s, state.custom, configuration) },
            )
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.theme))
                val themes = listOf(KeyboardTheme.SYSTEM) + KeyboardTheme.BUILTIN.keys + KeyboardTheme.CUSTOM
                Chips(themes, s.themeId, { it }) { id -> viewModel.update { it.copy(themeId = id) } }
                if (s.themeId == KeyboardTheme.CUSTOM) CustomColors(state.custom ?: KeyboardTheme.GRAPHITE)

                Setting(R.string.height_portrait, s.heightPortraitDp, KeyboardSettings.HEIGHT_DP) { v ->
                    copy(heightPortraitDp = v)
                }
                Setting(R.string.height_landscape, s.heightLandscapeDp, KeyboardSettings.HEIGHT_DP) { v ->
                    copy(heightLandscapeDp = v)
                }
                Setting(R.string.width_portrait, s.widthPercent, KeyboardSettings.WIDTH_PERCENT) { v ->
                    copy(widthPercent = v)
                }
                Setting(R.string.width_landscape, s.widthLandscapePercent, KeyboardSettings.WIDTH_PERCENT) { v ->
                    copy(widthLandscapePercent = v)
                }
                Text(stringResource(R.string.alignment))
                Chips(OneHandMode.entries, s.oneHandMode, { it.name }) { m -> viewModel.update { it.copy(oneHandMode = m) } }
                Setting(R.string.spacing, s.keySpacingDp, KeyboardSettings.SPACING_DP) { v -> copy(keySpacingDp = v) }
                Setting(R.string.radius, s.cornerRadiusDp, KeyboardSettings.RADIUS_DP) { v -> copy(cornerRadiusDp = v) }
                Setting(R.string.font_size, s.fontSizeSp, KeyboardSettings.FONT_SP) { v -> copy(fontSizeSp = v) }
                Text(stringResource(R.string.font))
                Chips(KeyFont.entries, s.keyFont, { it.name }) { f -> viewModel.update { it.copy(keyFont = f) } }
                Setting(R.string.opacity, s.keyOpacityPercent, KeyboardSettings.OPACITY_PERCENT) { v ->
                    copy(keyOpacityPercent = v)
                }
                Toggle(R.string.vibration, s.vibration) { on -> viewModel.update { it.copy(vibration = on) } }
                Toggle(R.string.sound, s.sound) { on -> viewModel.update { it.copy(sound = on) } }
            }
        }
    }

    /** The value is written when the finger lifts, not on every frame of the drag. */
    @Composable
    private fun Setting(label: Int, value: Int, range: IntRange, change: KeyboardSettings.(Int) -> KeyboardSettings) {
        var current by remember(value) { mutableFloatStateOf(value.toFloat()) }
        Text(stringResource(label, current.roundToInt()))
        Slider(
            value = current,
            onValueChange = { current = it },
            onValueChangeFinished = { viewModel.update { it.change(current.roundToInt()) } },
            valueRange = range.first.toFloat()..range.last.toFloat(),
        )
    }

    @Composable
    private fun CustomColors(theme: KeyboardTheme) {
        val names = stringResource(R.string.color_names).split('|')
        var colors by remember(theme) { mutableStateOf(theme.colors()) }
        Text(stringResource(R.string.custom_colors))
        colors.forEachIndexed { index, color ->
            OutlinedTextField(
                value = color,
                isError = !KeyboardTheme.GRAPHITE.copy(key = color).isValid,
                label = { Text(names[index]) },
                singleLine = true,
                onValueChange = { text ->
                    colors = colors.toMutableList().also { it[index] = text.take(9) }
                    val c = colors
                    val edited = KeyboardTheme(c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7])
                    if (edited.isValid) viewModel.saveColors(edited)
                },
            )
        }
    }

    @Composable
    private fun Toggle(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(label), Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }

    @Composable
    private fun <T> Chips(options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { option ->
                FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(name(option)) })
            }
        }
    }
}
