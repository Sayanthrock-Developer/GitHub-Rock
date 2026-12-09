package com.sayanthrock.githubrock.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadmeUrlResolverTest {
    private fun resolve(url: String, image: Boolean = false) =
        ReadmeUrlResolver.resolve(url, "octo", "hello-world", "main", image)

    @Test fun `external https link stays external`() {
        assertEquals("https://example.com/docs", resolve("https://example.com/docs"))
    }

    @Test fun `http link upgrades to https and protocol relative resolves`() {
        assertEquals("https://example.com/docs", resolve("http://example.com/docs"))
        assertEquals("https://example.com/docs", resolve("//example.com/docs"))
    }

    @Test fun `relative link resolves against repository blob`() {
        assertEquals(
            "https://github.com/octo/hello-world/blob/main/docs/guide.md",
            resolve("docs/guide.md")
        )
        assertEquals(
            "https://github.com/octo/hello-world/blob/main/docs/guide.md",
            resolve("./docs/guide.md")
        )
        assertEquals(
            "https://github.com/octo/hello-world/blob/docs/guide.md",
            resolve("../docs/guide.md")
        )
    }

    @Test fun `relative image resolves against raw content`() {
        assertEquals(
            "https://raw.githubusercontent.com/octo/hello-world/main/assets/logo.png",
            resolve("assets/logo.png", image = true)
        )
    }

    @Test fun `anchor resolves to repository section`() {
        assertEquals(
            "https://github.com/octo/hello-world#installation",
            resolve("#installation")
        )
    }

    @Test fun `link title and spaces are handled`() {
        assertEquals(
            "https://github.com/octo/hello-world/blob/main/my%20file.md",
            resolve("my file.md \"Title\"")
        )
    }

    @Test fun `unsafe schemes never resolve`() {
        assertNull(resolve("javascript:alert(1)"))
        assertNull(resolve("file:///etc/passwd"))
        assertNull(resolve("intent://scan"))
        assertNull(resolve("https://user:pass@example.com/"))
    }

    @Test fun `relative link without repository does not resolve`() {
        assertNull(ReadmeUrlResolver.resolve("docs/guide.md", null, null, null))
    }
}
