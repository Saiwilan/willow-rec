package com.willow.app.ui.search

import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.willow.app.WillowApp
import com.willow.app.data.RecordingEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class SearchFilter(val label: String) {
    ALL("All"),
    TRANSCRIPTS("Transcripts"),
    CAPTURES("Captures"),
}

data class SearchResult(
    val recording: RecordingEntity,
    val snippet: String?,
)

class SearchViewModel(app: WillowApp) : AndroidViewModel(app) {

    private val repository = app.repository
    val playback = app.playback

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    private val _filter = MutableStateFlow(SearchFilter.ALL)
    val filter: StateFlow<SearchFilter> = _filter

    val results: StateFlow<List<SearchResult>> =
        combine(_query, _filter, repository.recordings()) { q, f, all ->
            val trimmed = q.trim()
            all.asSequence()
                .filter { entity ->
                    when (f) {
                        SearchFilter.ALL -> true
                        SearchFilter.TRANSCRIPTS -> !entity.transcript.isNullOrBlank() || !entity.formattedTranscript.isNullOrBlank()
                        SearchFilter.CAPTURES -> !entity.screenshotPath.isNullOrBlank()
                    }
                }
                .filter { entity ->
                    trimmed.isEmpty() || matchesQuery(entity, trimmed)
                }
                .map { entity ->
                    SearchResult(
                        recording = entity,
                        snippet = buildSnippet(entity, trimmed),
                    )
                }
                .toList()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playbackState get() = playback.state

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setFilter(filter: SearchFilter) {
        _filter.value = filter
    }

    fun togglePlayback(recording: RecordingEntity) {
        playback.toggle(recording.id, recording.filePath)
    }

    private fun matchesQuery(entity: RecordingEntity, query: String): Boolean =
        entity.title.contains(query, ignoreCase = true) ||
            (entity.transcript?.contains(query, ignoreCase = true) == true) ||
            (entity.formattedTranscript?.contains(query, ignoreCase = true) == true) ||
            (entity.transcriptLanguage?.contains(query, ignoreCase = true) == true)

    private fun buildSnippet(entity: RecordingEntity, query: String): String? {
        val text = entity.formattedTranscript?.takeIf { it.isNotBlank() }
            ?: entity.transcript?.takeIf { it.isNotBlank() }
            ?: return null
        val cleaned = text.replace('\n', ' ').trim()
        if (query.isEmpty()) {
            return if (cleaned.length <= 96) cleaned else cleaned.take(96).trimEnd() + "…"
        }
        val idx = cleaned.indexOf(query, ignoreCase = true)
        if (idx < 0) {
            return if (cleaned.length <= 96) cleaned else cleaned.take(96).trimEnd() + "…"
        }
        val start = (idx - 28).coerceAtLeast(0)
        val end = (idx + query.length + 64).coerceAtMost(cleaned.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < cleaned.length) "…" else ""
        return prefix + cleaned.substring(start, end).trim() + suffix
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as WillowApp
                SearchViewModel(app)
            }
        }
    }
}
