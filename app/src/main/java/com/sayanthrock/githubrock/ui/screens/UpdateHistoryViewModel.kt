package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.data.local.UpdateHistoryDao
import com.sayanthrock.githubrock.data.local.UpdateHistoryEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UpdateHistoryDayGroup(
    val date: LocalDate,
    val label: String,
    val entries: List<UpdateHistoryEntity>
)

internal fun groupUpdateHistoryByDate(
    entries: List<UpdateHistoryEntity>,
    today: LocalDate = LocalDate.now(ZoneId.of("Asia/Kolkata")),
    zone: ZoneId = ZoneId.of("Asia/Kolkata")
): List<UpdateHistoryDayGroup> {
    val yesterday = today.minusDays(1)
    val formatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    return entries
        .sortedByDescending { it.installedAt }
        .groupBy { Instant.ofEpochMilli(it.installedAt).atZone(zone).toLocalDate() }
        .map { (date, dayEntries) ->
            val label = when (date) {
                today -> "Today"
                yesterday -> "Yesterday"
                else -> date.format(formatter)
            }
            UpdateHistoryDayGroup(date = date, label = label, entries = dayEntries)
        }
}

internal fun formatUpdateVersionTransition(previousVersion: String?, newVersion: String): String =
    if (!previousVersion.isNullOrBlank() && previousVersion != newVersion) {
        "$previousVersion → $newVersion"
    } else {
        "Installed $newVersion"
    }

@HiltViewModel
class UpdateHistoryViewModel @Inject constructor(
    private val dao: UpdateHistoryDao
) : ViewModel() {
    val entries: StateFlow<List<UpdateHistoryEntity>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun clear() {
        viewModelScope.launch { dao.clear() }
    }
}
