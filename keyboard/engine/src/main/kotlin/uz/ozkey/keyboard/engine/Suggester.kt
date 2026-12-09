package uz.ozkey.keyboard.engine

import java.text.Normalizer
import java.util.Locale

/** Offline word list. [words] are ordered from most to least frequent. */
class Suggester(words: List<String>, private val personal: Map<String, Int>, val correctsTypos: Boolean) {

    private class Entry(val word: String, val key: String, val rank: Int)

    private val entries: List<Entry>
    private val byWord: Map<String, Entry>
    private val letters: List<Char>

    /** Words the user typed, with counts; updated while typing so new habits show up at once. */
    private val own = HashMap<String, Int>(personal)
    private val ownKeys = HashMap<String, String>()

    /** Counts a finished word. Only words typed at least twice are suggested. */
    fun record(word: String) {
        val w = clean(word)
        if (w.length < 2 || w.any { it.isDigit() }) return
        own.merge(w, 1, Int::plus)
        ownKeys.getOrPut(w) { key(w) }
    }

    init {
        // A word typed at least twice is treated as known and ranked first.
        val own = personal.filterValues { it >= 2 }.entries.sortedByDescending { it.value }.map { it.key }
        val all = (own + words).distinctBy { clean(it) }
        entries = all.mapIndexed { rank, w -> Entry(w, key(w), rank) }.sortedBy { it.key }
        byWord = entries.associateBy { clean(it.word) }
        letters = words.take(3000).flatMap { clean(it).toList() }.distinct()
    }

    /** All words, most frequent first, as swipe candidates. */
    val ranked: List<String> by lazy { entries.sortedBy { it.rank }.map { clean(it.word) } }

    fun isKnown(word: String) = clean(word) in byWord

    /** Completions of [typed]. "ozbek" and the old spelling "o'zbek" both find "özbek". */
    fun suggest(typed: String, limit: Int = 3): List<String> {
        if (typed.isEmpty()) return emptyList()
        val prefix = key(typed)
        var index = entries.binarySearch { it.key.compareTo(prefix) }
        if (index < 0) index = -index - 1
        while (index > 0 && entries[index - 1].key == prefix) index--
        val mine = own.entries.filter { it.value >= 2 }.filter { (w, _) -> ownKeys.getOrPut(w) { key(w) }.startsWith(prefix) }
            .sortedByDescending { it.value }.map { it.key }
        val found = mutableListOf<Entry>()
        while (index < entries.size && entries[index].key.startsWith(prefix)) found += entries[index++]
        val exact = clean(typed)
        return (mine + found.sortedBy { it.rank }.map { it.word }).distinctBy { clean(it) }
            .filter { clean(it) != exact }.take(limit).map { matchCase(it, typed) }
    }

    /** The most frequent word one edit away from an unknown [typed] word, or null. */
    fun correction(typed: String): String? {
        val word = clean(typed)
        if (!correctsTypos || word.length < 3 || isKnown(word) || typed.drop(1).any(Char::isUpperCase)) return null
        val edits = sequence {
            for (i in 0..word.length) {
                val head = word.substring(0, i)
                val tail = word.substring(i)
                if (tail.isNotEmpty()) yield(head + tail.drop(1))
                if (tail.length > 1) yield(head + tail[1] + tail[0] + tail.drop(2))
                for (c in letters) {
                    if (tail.isNotEmpty()) yield(head + c + tail.drop(1))
                    yield(head + c + tail)
                }
            }
        }
        return edits.mapNotNull(byWord::get).minByOrNull { it.rank }?.let { matchCase(it.word, typed) }
    }

    private fun matchCase(word: String, typed: String) =
        if (typed.first().isUpperCase()) word.replaceFirstChar { it.uppercase(Locale.ROOT) } else word

    companion object {
        private val APOSTROPHES = Regex("[‘’ʻʼ`´]")

        fun clean(text: String): String =
            Normalizer.normalize(text, Normalizer.Form.NFC).lowercase(Locale.ROOT).replace(APOSTROPHES, "'")

        /** Search key: old Uzbek spellings and missing diacritics compare equal to the new letters. */
        fun key(text: String): String = clean(text)
            .replace("o'", "o").replace("g'", "g").replace("sh", "s").replace("ch", "c")
            .replace('ö', 'o').replace('ğ', 'g').replace('ş', 's').replace('ç', 'c').replace('ё', 'е')
    }
}
