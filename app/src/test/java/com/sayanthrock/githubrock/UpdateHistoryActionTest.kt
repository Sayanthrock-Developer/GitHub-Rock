package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.local.UpdateHistoryAction
import com.sayanthrock.githubrock.data.local.UpdateHistoryEntity
import com.sayanthrock.githubrock.data.repository.classifyUpdateHistoryAction
import com.sayanthrock.githubrock.ui.screens.filterUpdateHistory
import com.sayanthrock.githubrock.ui.screens.updateHistoryActionLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateHistoryActionTest {
    @Test
    fun classifiesFromVersionCodes() {
        assertEquals(
            UpdateHistoryAction.INSTALL,
            classifyUpdateHistoryAction(null, null, "1.0", 10)
        )
        assertEquals(
            UpdateHistoryAction.UPDATE,
            classifyUpdateHistoryAction("1.0", 10, "1.1", 11)
        )
        assertEquals(
            UpdateHistoryAction.DOWNGRADE,
            classifyUpdateHistoryAction("1.1", 11, "1.0", 10)
        )
        assertEquals(
            UpdateHistoryAction.REINSTALL,
            classifyUpdateHistoryAction("1.0", 10, "1.0", 10)
        )
    }

    @Test
    fun classifiesFromNamesWhenCodesMissing() {
        assertEquals(
            UpdateHistoryAction.UPDATE,
            classifyUpdateHistoryAction("1.0", null, "2.0", null)
        )
        assertEquals(
            UpdateHistoryAction.DOWNGRADE,
            classifyUpdateHistoryAction("2.0", null, "1.0", null)
        )
        assertEquals(
            UpdateHistoryAction.DOWNGRADE,
            classifyUpdateHistoryAction("2.0", null, "1.0", null, deliberateDowngrade = true)
        )
    }

    @Test
    fun legacyRowsAreLabelledHonestlyAndFilterable() {
        val legacyInstall = UpdateHistoryEntity(
            id = 1, packageName = "a", appName = "A", newVersionName = "1.0"
        )
        val downgrade = UpdateHistoryEntity(
            id = 2, packageName = "b", appName = "B",
            previousVersionName = "2.0", newVersionName = "1.0",
            action = UpdateHistoryAction.DOWNGRADE
        )
        assertEquals("Installed", updateHistoryActionLabel(legacyInstall))
        assertEquals("Downgraded", updateHistoryActionLabel(downgrade))
        assertEquals(
            listOf(2L),
            filterUpdateHistory(listOf(legacyInstall, downgrade), UpdateHistoryAction.DOWNGRADE)
                .map { it.id }
        )
        assertEquals(
            listOf(1L),
            filterUpdateHistory(listOf(legacyInstall, downgrade), UpdateHistoryAction.INSTALL)
                .map { it.id }
        )
    }
}
