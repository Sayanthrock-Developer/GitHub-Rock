package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.RepositoryCreationForm
import com.sayanthrock.githubrock.core.model.RepositoryHashAlgorithm
import com.sayanthrock.githubrock.core.util.GitObjectId
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Sha256RepositoryTest {
    @Test fun accepts40And64HexObjectIds() {
        assertTrue(GitObjectId.isValid("a".repeat(40)))
        assertTrue(GitObjectId.isValid("0123456789abcdef".repeat(4)))
        assertTrue(GitObjectId.isSha1("b".repeat(40)))
        assertTrue(GitObjectId.isSha256("c".repeat(64)))
    }

    @Test fun rejectsInvalidLengthsAndNonHex() {
        assertFalse(GitObjectId.isValid("a".repeat(39)))
        assertFalse(GitObjectId.isValid("a".repeat(41)))
        assertFalse(GitObjectId.isValid("a".repeat(63)))
        assertFalse(GitObjectId.isValid("z".repeat(40)))
        assertFalse(GitObjectId.isValid(""))
    }

    @Test fun shortDisplayStaysShortForBoth() {
        assertEquals("abcdefg".take(7), GitObjectId.short("abcdefg" + "0".repeat(33)))
        assertEquals(7, GitObjectId.short("f".repeat(64)).length)
    }

    @Test fun createPayloadIncludesChosenAlgorithm() {
        val sha256 = RepositoryCreationForm(
            ownerLogin = "owner", name = "repo",
            hashAlgorithm = RepositoryHashAlgorithm.Sha256
        ).toRequest()
        assertEquals("sha256", sha256.hashAlgorithm)
        val encoded = Json.encodeToString(
            com.sayanthrock.githubrock.core.model.CreateRepositoryRequest.serializer(), sha256
        )
        assertTrue(encoded.contains("\"hash_algorithm\":\"sha256\""))

        val default = RepositoryCreationForm(ownerLogin = "owner", name = "repo").toRequest()
        assertEquals("sha1", default.hashAlgorithm)
    }

    @Test fun apiValuesMapBack() {
        assertEquals(RepositoryHashAlgorithm.Sha1, RepositoryHashAlgorithm.fromApi("sha1"))
        assertEquals(RepositoryHashAlgorithm.Sha256, RepositoryHashAlgorithm.fromApi("sha256"))
        assertEquals(null, RepositoryHashAlgorithm.fromApi("md5"))
        assertEquals(null, RepositoryHashAlgorithm.fromApi(null))
    }
}
