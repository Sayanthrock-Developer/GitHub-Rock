package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.network.GitHubRestApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.PUT

/**
 * GitHub's real notification endpoints: one thread is marked read with
 * PATCH (PUT on the thread path does not exist and always failed),
 * mark-all is PUT /notifications, unsubscribe is DELETE subscription.
 */
class NotificationEndpointContractTest {
    private fun method(name: String) =
        GitHubRestApi::class.java.methods.first { it.name == name }

    @Test fun markOneThreadReadUsesPatch() {
        val patch = method("markNotificationRead").getAnnotation(PATCH::class.java)
        assertNotNull(patch)
        assertEquals("notifications/threads/{threadId}", patch!!.value)
    }

    @Test fun markThreadDoneUsesDelete() {
        val delete = method("markNotificationDone").getAnnotation(DELETE::class.java)
        assertNotNull(delete)
        assertEquals("notifications/threads/{threadId}", delete!!.value)
    }

    @Test fun markAllReadUsesPutNotifications() {
        val put = method("markNotificationsRead").getAnnotation(PUT::class.java)
        assertNotNull(put)
        assertEquals("notifications", put!!.value)
    }

    @Test fun listAndUnsubscribeEndpointsStayReal() {
        assertEquals("notifications", method("notifications").getAnnotation(GET::class.java)!!.value)
        assertEquals(
            "notifications/threads/{threadId}/subscription",
            method("unsubscribeNotificationThread").getAnnotation(DELETE::class.java)!!.value
        )
    }
}
