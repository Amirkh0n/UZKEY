package uz.ozkey.app.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import uz.ozkey.app.R
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.KeyConfig
import uz.ozkey.core.model.KeyPosition
import uz.ozkey.core.model.LayerId
import uz.ozkey.core.model.LayoutValidator
import uz.ozkey.core.model.ModifierKey
import uz.ozkey.core.model.Panel
import uz.ozkey.core.model.SpecialKey
import uz.ozkey.core.model.addKeyAfter
import uz.ozkey.core.model.keyAt
import uz.ozkey.core.model.removeKey
import uz.ozkey.core.model.replaceKey
import uz.ozkey.core.model.setRowHeight
import uz.ozkey.core.model.swapKeys

@Composable
fun LayoutEditorScreen(
    state: EditorState,
    viewModel: LayoutEditorViewModel,
    onImport: () -> Unit,
    onExport: () -> Unit,
) {
    Column(
        Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Chips(LayerId.entries, state.layout.layer, { it.name }) { viewModel.open(it) }
        Text(stringResource(R.string.editor_hint), style = MaterialTheme.typography.bodySmall)
        Preview(state, viewModel)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.save() }) { Text(stringResource(R.string.save)) }
            OutlinedButton(onClick = { viewModel.reset() }) { Text(stringResource(R.string.reset)) }
            OutlinedButton(onClick = onImport) { Text(stringResource(R.string.import_file)) }
            OutlinedButton(onClick = onExport) { Text(stringResource(R.string.export_file)) }
        }
        state.message?.let {
            Text(if (it.isEmpty()) stringResource(R.string.saved) else stringResource(R.string.error, it))
        }
        val position = state.selected ?: return@Column
        val key = state.layout.keyAt(position) ?: return@Column
        KeyForm(state, position, key, viewModel)
    }
}

@Composable
private fun Preview(state: EditorState, viewModel: LayoutEditorViewModel) {
    val bounds = remember(state.layout) { mutableStateMapOf<KeyPosition, Rect>() }
    val layout by rememberUpdatedState(state.layout)
    Column {
        state.layout.rows.forEachIndexed { rowIndex, row ->
            Row(Modifier.fillMaxWidth().height((44 * row.heightWeight).dp)) {
                row.keys.forEachIndexed { index, key ->
                    val position = KeyPosition(rowIndex, index)
                    var pointer = Offset.Zero
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = if (state.selected == position) {
                            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(key.widthWeight).height((44 * row.heightWeight).dp).padding(1.dp)
                            .onGloballyPositioned { bounds[position] = it.boundsInRoot() }
                            .pointerInput(state.layout, position) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { pointer = (bounds[position]?.topLeft ?: Offset.Zero) + it },
                                    onDrag = { change, amount -> change.consume(); pointer += amount },
                                    onDragEnd = {
                                        val target = bounds.entries.firstOrNull { it.value.contains(pointer) }?.key
                                        if (target != null && layout.keyAt(target) != null) {
                                            viewModel.edit(keepSelection = false) { it.swapKeys(position, target) }
                                        }
                                    },
                                )
                            }
                            .clickable { viewModel.select(position) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(key.label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

private enum class ActionType { TEXT, KEY, MODIFIER, LAYER, BACKSPACE, ENTER, PANEL, LANGUAGE }

private fun KeyAction.type() = when (this) {
    is KeyAction.CommitText -> ActionType.TEXT
    is KeyAction.SendKey -> ActionType.KEY
    is KeyAction.ToggleModifier, is KeyAction.LockModifier -> ActionType.MODIFIER
    is KeyAction.SwitchLayer -> ActionType.LAYER
    KeyAction.Backspace -> ActionType.BACKSPACE
    KeyAction.Enter -> ActionType.ENTER
    is KeyAction.OpenPanel -> ActionType.PANEL
    KeyAction.NextLanguage -> ActionType.LANGUAGE
    is KeyAction.AcceptSuggestion -> ActionType.TEXT
}

private fun defaultAction(type: ActionType, label: String): KeyAction = when (type) {
    ActionType.TEXT -> KeyAction.CommitText(label)
    ActionType.KEY -> KeyAction.SendKey(SpecialKey.TAB)
    ActionType.MODIFIER -> KeyAction.ToggleModifier(ModifierKey.CTRL)
    ActionType.LAYER -> KeyAction.SwitchLayer(LayerId.LETTERS)
    ActionType.BACKSPACE -> KeyAction.Backspace
    ActionType.ENTER -> KeyAction.Enter
    ActionType.PANEL -> KeyAction.OpenPanel(Panel.SNIPPETS)
    ActionType.LANGUAGE -> KeyAction.NextLanguage
}

@Composable
private fun KeyForm(state: EditorState, position: KeyPosition, key: KeyConfig, viewModel: LayoutEditorViewModel) {
    fun update(changed: KeyConfig) = viewModel.edit { it.replaceKey(position, changed) }

    OutlinedTextField(
        value = key.label,
        onValueChange = { update(key.copy(label = it.take(LayoutValidator.MAX_LABEL))) },
        label = { Text(stringResource(R.string.label)) },
    )
    Chips(ActionType.entries, key.action.type(), { it.name }) { update(key.copy(action = defaultAction(it, key.label))) }
    when (val action = key.action) {
        is KeyAction.CommitText -> OutlinedTextField(
            value = action.text,
            onValueChange = { update(key.copy(action = KeyAction.CommitText(it.take(LayoutValidator.MAX_TEXT)))) },
            label = { Text(stringResource(R.string.text_value)) },
        )
        is KeyAction.SendKey -> Chips(SpecialKey.entries, action.key, { it.name }) {
            update(key.copy(action = KeyAction.SendKey(it)))
        }
        is KeyAction.ToggleModifier -> Chips(ModifierKey.entries, action.modifier, { it.name }) {
            update(key.copy(action = KeyAction.ToggleModifier(it), longPressAction = KeyAction.LockModifier(it)))
        }
        is KeyAction.SwitchLayer -> Chips(LayerId.entries - LayerId.DEVELOPER, action.layer, { it.name }) {
            update(key.copy(action = KeyAction.SwitchLayer(it)))
        }
        is KeyAction.OpenPanel -> Chips(Panel.entries, action.panel, { it.name }) {
            update(key.copy(action = KeyAction.OpenPanel(it)))
        }
        else -> Unit
    }
    val long = key.longPressAction
    if (long == null || long is KeyAction.CommitText) {
        OutlinedTextField(
            value = (long as? KeyAction.CommitText)?.text.orEmpty(),
            onValueChange = { text ->
                update(key.copy(longPressAction = text.takeIf { it.isNotEmpty() }?.let(KeyAction::CommitText)))
            },
            label = { Text(stringResource(R.string.long_press_text)) },
        )
    }
    Text(stringResource(R.string.width))
    Slider(
        value = key.widthWeight,
        onValueChange = { update(key.copy(widthWeight = it)) },
        valueRange = LayoutValidator.WIDTH,
    )
    if (state.layout.layer != LayerId.DEVELOPER) {
        Text(stringResource(R.string.row_height))
        Slider(
            value = state.layout.rows[position.row].heightWeight,
            onValueChange = { h -> viewModel.edit { it.setRowHeight(position.row, h) } },
            valueRange = LayoutValidator.HEIGHT,
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Switch(checked = key.enabled, onCheckedChange = { update(key.copy(enabled = it)) })
        Text(stringResource(R.string.enabled))
        OutlinedButton(
            onClick = { viewModel.edit { it.addKeyAfter(position) } },
            enabled = state.layout.rows[position.row].keys.size < LayoutValidator.MAX_KEYS,
        ) { Text(stringResource(R.string.add_key)) }
        OutlinedButton(onClick = { viewModel.edit(keepSelection = false) { it.removeKey(position) } }) {
            Text(stringResource(R.string.delete_key))
        }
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
