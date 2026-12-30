package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.settings.RemoteImageCategory
import com.sayanthrock.githubrock.data.settings.RemoteImageOverride
import com.sayanthrock.githubrock.data.settings.RemoteImagePlaceholder
import com.sayanthrock.githubrock.data.settings.RemoteImageShape
import org.junit.Assert.assertEquals
import com.sayanthrock.githubrock.data.settings.RemoteImageSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteImageSettingsTest {
    @Test
    fun globalSettingControlsInheritedCategories() {
        val settings = RemoteImageSettings(allEnabled = false)

        assertFalse(settings.isEnabled(RemoteImageCategory.Avatars))
        assertFalse(settings.isEnabled(RemoteImageCategory.RepositoryArtwork))
        assertFalse(settings.isEnabled(RemoteImageCategory.ProfileRepository))
    }

    @Test
    fun categoryOverrideWinsOverGlobalSetting() {
        val settings = RemoteImageSettings(
            allEnabled = false,
            avatarOverride = RemoteImageOverride.Enabled,
            repositoryArtworkOverride = RemoteImageOverride.Disabled
        )

        assertTrue(settings.isEnabled(RemoteImageCategory.Avatars))
        assertFalse(settings.isEnabled(RemoteImageCategory.RepositoryArtwork))
        assertFalse(settings.isEnabled(RemoteImageCategory.ProfileRepository))
    }

    @Test
    fun shapeAndPlaceholderStoredValuesRoundTrip() {
        assertEquals(RemoteImageShape.Square, RemoteImageShape.fromStored("Square"))
        assertEquals(RemoteImageShape.Adaptive, RemoteImageShape.fromStored("Adaptive"))
        assertEquals(RemoteImageShape.Rounded, RemoteImageShape.fromStored("unknown"))
        assertEquals(RemoteImagePlaceholder.Icon, RemoteImagePlaceholder.fromStored("Icon"))
        assertEquals(RemoteImagePlaceholder.None, RemoteImagePlaceholder.fromStored("None"))
        assertEquals(RemoteImagePlaceholder.Initials, RemoteImagePlaceholder.fromStored(null))
    }

    @Test
    fun disabledGlobalCanStillAllowSelectedCategories() {
        val settings = RemoteImageSettings(
            allEnabled = false,
            avatarOverride = RemoteImageOverride.Enabled,
            profileRepositoryOverride = RemoteImageOverride.Enabled
        )

        assertTrue(settings.isEnabled(RemoteImageCategory.Avatars))
        assertTrue(settings.isEnabled(RemoteImageCategory.ProfileRepository))
    }
}
