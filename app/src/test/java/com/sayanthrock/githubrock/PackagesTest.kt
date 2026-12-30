package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.githubPackageTypes
import com.sayanthrock.githubrock.ui.screens.packagesFriendlyError
import com.sayanthrock.githubrock.ui.screens.parseGitHubPackage
import com.sayanthrock.githubrock.ui.screens.parseGitHubPackageVersion
import com.sayanthrock.githubrock.ui.screens.parsePackageDownloadCount
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class PackagesTest {
    @Test fun parsesPackageFromRestShape() {
        val json = Json.parseToJsonElement(
            """
            {
              "id": 40201,
              "name": "octo-name",
              "package_type": "rubygems",
              "owner": {"login": "octocat", "type": "User"},
              "version_count": 3,
              "visibility": "public",
              "html_url": "https://github.com/octocat/octo-name-repo/packages/40201",
              "created_at": "2019-10-20T14:17:14Z",
              "updated_at": "2019-10-20T14:17:14Z",
              "repository": {"full_name": "octocat/octo-name-repo"}
            }
            """.trimIndent()
        ).jsonObject
        val pkg = parseGitHubPackage(json)
        assertEquals(40201L, pkg?.id)
        assertEquals("octo-name", pkg?.name)
        assertEquals("rubygems", pkg?.packageType)
        assertEquals("octocat", pkg?.ownerLogin)
        assertFalse(pkg!!.ownerIsOrganization)
        assertEquals(3L, pkg.versionCount)
        assertEquals("octocat/octo-name-repo", pkg.repositoryFullName)
        // The REST Packages API does not return a download count here, so
        // none may be invented.
        assertNull(pkg.downloadCount)
    }

    @Test fun parsesOrganizationPackage() {
        val json = Json.parseToJsonElement(
            """
            {
              "id": 7,
              "name": "@sayanthrock/tools",
              "package_type": "npm",
              "owner": {"login": "Sayanthrock-Developer", "type": "Organization"},
              "version_count": 1,
              "visibility": "private",
              "repository": null
            }
            """.trimIndent()
        ).jsonObject
        val pkg = parseGitHubPackage(json)
        assertTrue(pkg!!.ownerIsOrganization)
        assertEquals("@sayanthrock/tools", pkg.name)
        assertNull(pkg.repositoryFullName)
    }

    @Test fun missingRequiredPackageFieldsAreRejected() {
        val noType = Json.parseToJsonElement("""{"id": 1, "name": "x"}""").jsonObject
        assertNull(parseGitHubPackage(noType))
        val noId = Json.parseToJsonElement(
            """{"name": "x", "package_type": "npm"}"""
        ).jsonObject
        assertNull(parseGitHubPackage(noId))
    }

    @Test fun parsesContainerVersionWithTags() {
        val json = Json.parseToJsonElement(
            """
            {
              "id": 331534419,
              "name": "sha256:abc123",
              "url": "https://api.github.com/users/octocat/packages/container/app/versions/331534419",
              "package_html_url": "https://github.com/users/octocat/packages/container/package/app",
              "created_at": "2026-12-01T10:00:00Z",
              "updated_at": "2026-12-02T10:00:00Z",
              "html_url": "https://github.com/users/octocat/packages/container/app/331534419",
              "metadata": {
                "package_type": "container",
                "container": {"tags": ["latest", "v1.0.0"]}
              }
            }
            """.trimIndent()
        ).jsonObject
        val version = parseGitHubPackageVersion(json)
        assertEquals(331534419L, version?.id)
        assertEquals(listOf("latest", "v1.0.0"), version?.tags)
        assertNull(version!!.downloadCount)
        assertNull(version.license)
    }

    @Test fun downloadCountOnlyWhenApiReturnsOne() {
        val absent = Json.parseToJsonElement("""{"id": 1, "name": "1.0.0"}""").jsonObject
        assertNull(parsePackageDownloadCount(absent))

        val direct = Json.parseToJsonElement(
            """{"id": 1, "name": "1.0.0", "download_count": 42}"""
        ).jsonObject
        assertEquals(42L, parsePackageDownloadCount(direct))
        assertEquals(42L, parseGitHubPackageVersion(direct)?.downloadCount)

        val nested = Json.parseToJsonElement(
            """{"id": 1, "name": "x", "statistics": {"downloads_total_count": 9}}"""
        ).jsonObject
        assertEquals(9L, parsePackageDownloadCount(nested))
    }

    @Test fun packageTypesMatchRestApi() {
        assertEquals(
            setOf("npm", "maven", "rubygems", "docker", "nuget", "container"),
            githubPackageTypes.toSet()
        )
    }

    @Test fun forbiddenExplainsPackagePermissionHonestly() {
        val body = "{}".toResponseBody("application/json".toMediaType())
        val message = packagesFriendlyError(HttpException(Response.error<Any>(403, body)))
        assertTrue(message.contains("read:packages"))
        assertTrue(message.contains("packages:read"))
        assertTrue(message.contains("admin"))
    }

    @Test fun unauthorizedAsksToSignIn() {
        val body = "{}".toResponseBody("application/json".toMediaType())
        val message = packagesFriendlyError(HttpException(Response.error<Any>(401, body)))
        assertTrue(message.contains("Sign in"))
    }
}
