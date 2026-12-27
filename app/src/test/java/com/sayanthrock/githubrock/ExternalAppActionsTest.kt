package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.util.ExternalAppActions
import org.junit.Assert.assertEquals
import org.junit.Test

/** Obtainium / App Manager deep links handed to the other apps. */
class ExternalAppActionsTest {
    @Test
    fun obtainiumLinkUsesDocumentedAddScheme() {
        assertEquals(
            "obtainium://add/https://github.com/ImranR98/Obtainium",
            ExternalAppActions.obtainiumLink("https://github.com/ImranR98/Obtainium")
        )
    }

    @Test
    fun appManagerLinkUsesDocumentedDetailsScheme() {
        assertEquals(
            "app-manager://details?id=io.github.muntashirakon.AppManager",
            ExternalAppActions.appManagerLink("io.github.muntashirakon.AppManager")
        )
    }
}
