package com.sayanthrock.githubrock.feature.automatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoMatchMatcherTest {
    private fun app(pkg: String, label: String = "Foo", system: Boolean = false,
                    signer: String? = null) =
        InstalledAppInfo(label, pkg, "1.0", 1, system, signer)
    private fun entry(pkg: String, name: String? = "Foo",
                      repo: String? = "https://github.com/acme/foo",
                      source: IndexSource = IndexSource.FDROID,
                      signer: String? = null) =
        VerifiedIndexEntry(pkg, name, repo, source, signer)

    @Test fun exactPackageWithRepoIsHighConfidence() {
        val result = AutoMatchMatcher.match(listOf(app("com.acme.foo")),
            listOf(entry("com.acme.foo")))
        assertEquals(1, result.size)
        assertEquals(MatchConfidence.HIGH, result[0].confidence)
        assertTrue(result[0].evidence.any { it.contains("exactly") })
    }

    @Test fun nameOnlyMatchIsLowAndLabelled() {
        val result = AutoMatchMatcher.match(listOf(app("com.other.foo")),
            listOf(entry("com.acme.foo")))
        assertEquals(1, result.size)
        assertEquals(MatchConfidence.LOW, result[0].confidence)
    }

    @Test fun systemAppsExcludedAndMultipleMatchesKept() {
        val result = AutoMatchMatcher.match(
            listOf(app("com.acme.foo"), app("com.sys", system = true)),
            listOf(entry("com.acme.foo"),
                   entry("com.acme.foo", repo = "https://codeberg.org/acme/foo"),
                   entry("com.sys")))
        assertEquals(2, result.size)
    }

    @Test fun dedupeTrackedAndRejected() {
        val dup = entry("com.acme.foo")
        val result = AutoMatchMatcher.match(listOf(app("com.acme.foo")),
            listOf(dup, dup), trackedPackageNames = setOf("com.acme.foo"))
        assertEquals(1, result.size); assertTrue(result[0].alreadyTracked)
        val rejected = AutoMatchMatcher.match(listOf(app("com.acme.foo")),
            listOf(dup), rejectedKeys = setOf(result[0].key))
        assertTrue(rejected.isEmpty())
    }

    @Test fun signerMatchRaisesScore() {
        val with = AutoMatchMatcher.match(
            listOf(app("com.acme.foo", signer = "ab12")),
            listOf(entry("com.acme.foo", signer = "AB:12")))[0]
        val without = AutoMatchMatcher.match(listOf(app("com.acme.foo")),
            listOf(entry("com.acme.foo")))[0]
        assertTrue(with.score > without.score)
    }

    @Test fun fdroidIndexParsing() {
        val json = """{"apps":[{"packageName":"com.acme.foo","name":"Foo",
            "sourceCode":"https://github.com/acme/foo"}],
            "packages":{"com.acme.foo":[{"versionName":"2.0","signer":"ab12"}]}}"""
        val parsed = FdroidIndexProvider.parseIndexV1(json, IndexSource.FDROID)
        assertEquals(1, parsed.size)
        assertEquals("https://github.com/acme/foo", parsed[0].sourceRepoUrl)
        assertEquals("2.0", parsed[0].latestVersionName)
    }
}
