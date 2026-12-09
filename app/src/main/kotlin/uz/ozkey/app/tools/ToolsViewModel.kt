package uz.ozkey.app.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import uz.ozkey.core.model.ClipboardRepository
import uz.ozkey.core.model.CodeSnippet
import uz.ozkey.core.model.DictionaryRepository
import uz.ozkey.core.model.Profile
import uz.ozkey.core.model.ProfileRepository
import uz.ozkey.core.model.SettingsRepository
import uz.ozkey.core.model.SnippetRepository

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ToolsViewModel @Inject constructor(
    private val snippetRepository: SnippetRepository,
    private val profileRepository: ProfileRepository,
    private val clipboard: ClipboardRepository,
    private val settings: SettingsRepository,
    private val dictionary: DictionaryRepository,
) : ViewModel() {
    val query = MutableStateFlow("")
    val snippets = query.flatMapLatest(snippetRepository::search)
    val profiles = profileRepository.profiles
    val clipboardHistory = settings.settings.map { it.clipboardHistory }

    val words = settings.settings.flatMapLatest { dictionary.personal(it.activeLanguage) }
    fun deleteWord(id: Long) = launch { dictionary.delete(id) }
    fun clearWords() = launch { dictionary.clear() }

    fun save(snippet: CodeSnippet) = launch { snippetRepository.save(snippet) }
    fun delete(snippet: CodeSnippet) = launch { snippetRepository.delete(snippet.id) }
    fun create(profile: Profile) = launch { profileRepository.create(profile) }
    fun delete(profile: Profile) = launch { profileRepository.delete(profile) }
    fun clearClipboard() = launch { clipboard.clear() }

    /** Turning history off also erases what was stored. */
    fun setClipboardHistory(on: Boolean) = launch {
        settings.update { it.copy(clipboardHistory = on) }
        if (!on) clipboard.clear()
    }

    fun export(list: List<CodeSnippet>) = snippetRepository.export(list)

    fun import(text: String) = launch {
        try {
            snippetRepository.import(text)
        } catch (e: IllegalArgumentException) {
            // A bad file adds nothing.
        }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
