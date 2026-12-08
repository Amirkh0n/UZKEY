package uz.ozkey.app.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import uz.ozkey.core.model.KeyPosition
import uz.ozkey.core.model.KeyboardLayout
import uz.ozkey.core.model.LayerId
import uz.ozkey.core.model.LayoutRepository
import uz.ozkey.core.model.LayoutValidator

data class EditorState(
    val layout: KeyboardLayout,
    val selected: KeyPosition? = null,
    /** Result of the last save or import; empty string means success. */
    val message: String? = null,
)

@HiltViewModel
class LayoutEditorViewModel @Inject constructor(private val repository: LayoutRepository) : ViewModel() {

    private val mutableState = MutableStateFlow(EditorState(repository.builtin.getValue(LayerId.LETTERS)))
    val state = mutableState.asStateFlow()

    init {
        open(LayerId.LETTERS)
    }

    fun open(layer: LayerId) = viewModelScope.launch {
        mutableState.value = EditorState(repository.layouts.first().getValue(layer))
    }

    fun select(position: KeyPosition?) = mutableState.update { it.copy(selected = position, message = null) }

    fun edit(keepSelection: Boolean = true, change: (KeyboardLayout) -> KeyboardLayout) = mutableState.update {
        EditorState(change(it.layout), it.selected.takeIf { keepSelection })
    }

    fun save() = report { repository.save(state.value.layout) }

    fun reset() = viewModelScope.launch {
        val layer = state.value.layout.layer
        repository.reset(layer)
        mutableState.value = EditorState(repository.builtin.getValue(layer))
    }

    fun export(): String = Json.encodeToString(state.value.layout)

    /** Loads a file into the editor; it is applied to the keyboard only after Save. */
    fun import(text: String) = report { mutableState.value = EditorState(LayoutValidator.parse(text)) }

    fun fail(reason: String) = mutableState.update { it.copy(message = reason) }

    private fun report(block: suspend () -> Unit) = viewModelScope.launch {
        // SerializationException is an IllegalArgumentException.
        val message = try {
            block()
            ""
        } catch (e: IllegalArgumentException) {
            e.message?.lineSequence()?.first()?.take(80) ?: "format"
        }
        mutableState.update { it.copy(message = message) }
    }
}
