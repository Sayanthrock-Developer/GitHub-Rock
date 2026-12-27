package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.settings.CommentDraftKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommentDraftKeyTest {
    @Test fun ownerAndRepoCaseDoNotSplitDrafts() {
        assertEquals(
            CommentDraftKey.issue("SayanthRock", "GitHub-Rock", 12),
            CommentDraftKey.issue(" sayanthrock ", "github-rock", 12)
        )
    }

    @Test fun issueAndPullDraftsStaySeparate() {
        assertNotEquals(
            CommentDraftKey.issue("owner", "repo", 7),
            CommentDraftKey.pull("owner", "repo", 7)
        )
        assertNotEquals(
            CommentDraftKey.pull("owner", "repo", 7),
            CommentDraftKey.pull("owner", "repo", 8)
        )
    }

    @Test fun invalidTargetsHaveNoDraftKey() {
        assertNull(CommentDraftKey.issue("", "repo", 1))
        assertNull(CommentDraftKey.issue("owner", " ", 1))
        assertNull(CommentDraftKey.pull("owner", "repo", 0))
        assertNull(CommentDraftKey.pull("own/er", "repo", 1))
    }
}
