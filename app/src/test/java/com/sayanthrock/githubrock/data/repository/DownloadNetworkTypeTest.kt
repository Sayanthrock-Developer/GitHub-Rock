package com.sayanthrock.githubrock.data.repository

import androidx.work.NetworkType
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadNetworkTypeTest {
    @Test
    fun wifiOnlyWaitsForUnmeteredNetwork() {
        assertEquals(NetworkType.UNMETERED, downloadNetworkType(wifiOnly = true))
    }

    @Test
    fun defaultUsesAnyConnection() {
        assertEquals(NetworkType.CONNECTED, downloadNetworkType(wifiOnly = false))
    }
}
