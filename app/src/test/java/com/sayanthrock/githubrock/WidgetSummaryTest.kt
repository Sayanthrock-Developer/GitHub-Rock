package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.widget.WidgetSummary
import com.sayanthrock.githubrock.widget.widgetDownloadText
import com.sayanthrock.githubrock.widget.widgetNotificationText
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSummaryTest {

    private fun summary(
        signedIn: Boolean = true,
        unread: Int? = 0,
        active: Int = 0,
        completed: Int = 0,
        latest: String? = null
    ) = WidgetSummary(signedIn, unread, active, completed, latest)

    @Test
    fun notificationTextCoversGuestEmptyAndCounts() {
        assertEquals("Sign in to see notifications", widgetNotificationText(summary(signedIn = false)))
        assertEquals("Notifications unavailable", widgetNotificationText(summary(unread = null)))
        assertEquals("No unread notifications", widgetNotificationText(summary(unread = 0)))
        assertEquals("1 unread notification", widgetNotificationText(summary(unread = 1)))
        assertEquals("5 unread notifications", widgetNotificationText(summary(unread = 5)))
    }

    @Test
    fun downloadTextCoversActiveCompletedLatestAndEmpty() {
        assertEquals("2 downloading \u2022 3 ready", widgetDownloadText(summary(active = 2, completed = 3)))
        assertEquals("1 downloading", widgetDownloadText(summary(active = 1)))
        assertEquals("4 downloads ready", widgetDownloadText(summary(completed = 4)))
        assertEquals("Latest: app.apk", widgetDownloadText(summary(latest = "app.apk")))
        assertEquals("No downloads yet", widgetDownloadText(summary()))
    }
}
