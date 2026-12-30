package com.sayanthrock.githubrock.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscussionPollAnswerTest {
    @Test fun pollVoteMutationUsesAddDiscussionPollVote() {
        val mutation = discussionPollVoteMutation("DPO_abc123")
        assertTrue(mutation.contains("addDiscussionPollVote"))
        assertTrue(mutation.contains("pollOptionId: \"DPO_abc123\""))
    }

    @Test fun answerMutationsUseMarkAndUnmark() {
        assertTrue(
            discussionAnswerMutation("DC_abc123", markAsAnswer = true)
                .contains("markDiscussionCommentAsAnswer(input: {id: \"DC_abc123\"})")
        )
        assertTrue(
            discussionAnswerMutation("DC_abc123", markAsAnswer = false)
                .contains("unmarkDiscussionCommentAsAnswer(input: {id: \"DC_abc123\"})")
        )
    }

    @Test fun unsafeNodeIdsAreRejected() {
        assertNull(safeDiscussionNodeId(""))
        assertNull(safeDiscussionNodeId("x\") { viewer { login } }"))
        assertEquals("DC_abc-123=", safeDiscussionNodeId(" DC_abc-123= "))
    }
}
