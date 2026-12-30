package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.parseIssueOrPullRequestRef
import com.sayanthrock.githubrock.ui.screens.parseProjectBoard
import com.sayanthrock.githubrock.ui.screens.parseProjectList
import com.sayanthrock.githubrock.ui.screens.projectErrorMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositoryProjectsSectionTest {

    @Test fun parseProjectListReadsProjectsV2Nodes() {
        val data = Json.parseToJsonElement(
            """{"repository":{"projectsV2":{"nodes":[
                {"id":"PVT_1","title":"Roadmap","number":3,
                 "url":"https://github.com/orgs/example/projects/3",
                 "shortDescription":"Plan","closed":false},
                {"title":"Missing id"}
            ]}}}"""
        ).jsonObject
        val projects = parseProjectList(data)
        assertEquals(1, projects.size)
        assertEquals("Roadmap", projects.single().title)
        assertEquals(3, projects.single().number)
        assertTrue(parseProjectList(null).isEmpty())
    }

    @Test fun parseProjectBoardGroupsCardsByStatusField() {
        val data = Json.parseToJsonElement(
            """{"node":{
                "id":"PVT_1","title":"Roadmap","number":3,"closed":false,
                "fields":{"nodes":[
                    {},
                    {"id":"PVTF_status","name":"Status","options":[
                        {"id":"opt_todo","name":"Todo"},
                        {"id":"opt_done","name":"Done"}
                    ]},
                    {"id":"PVTF_priority","name":"Priority","options":[
                        {"id":"opt_high","name":"High"}
                    ]}
                ]},
                "items":{"totalCount":3,"nodes":[
                    {"id":"PVTI_1","type":"ISSUE",
                     "content":{"__typename":"Issue","title":"Fix crash","number":12,
                                "url":"https://github.com/example/repo/issues/12",
                                "state":"OPEN",
                                "repository":{"nameWithOwner":"example/repo"}},
                     "fieldValues":{"nodes":[
                        {"name":"High","optionId":"opt_high",
                         "field":{"id":"PVTF_priority","name":"Priority"}},
                        {"name":"Todo","optionId":"opt_todo",
                         "field":{"id":"PVTF_status","name":"Status"}}
                     ]}},
                    {"id":"PVTI_2","type":"DRAFT_ISSUE",
                     "content":{"__typename":"DraftIssue","title":"Idea","body":"Later"},
                     "fieldValues":{"nodes":[]}},
                    {"id":"PVTI_3","type":"PULL_REQUEST",
                     "content":{"__typename":"PullRequest","title":"Ship it","number":9,
                                "url":"https://github.com/example/repo/pull/9",
                                "state":"OPEN",
                                "repository":{"nameWithOwner":"example/repo"}},
                     "fieldValues":{"nodes":[
                        {"name":"Done","optionId":"opt_done",
                         "field":{"id":"PVTF_status","name":"Status"}}
                     ]}}
                ]}
            }}"""
        ).jsonObject
        val board = parseProjectBoard(data)
        assertEquals("PVTF_status", board?.statusFieldId)
        assertEquals(listOf("Todo", "Done"), board?.statusOptions?.map { it.name })
        assertEquals(3, board?.totalCount)
        val byId = board?.items.orEmpty().associateBy { it.id }
        assertEquals("opt_todo", byId["PVTI_1"]?.statusOptionId)
        assertEquals("#12 · example/repo · Issue · OPEN", byId["PVTI_1"]?.subtitle)
        assertNull(byId["PVTI_2"]?.statusOptionId)
        assertEquals("Draft item", byId["PVTI_2"]?.subtitle)
        assertEquals("opt_done", byId["PVTI_3"]?.statusOptionId)
        assertNull(parseProjectBoard(null))
    }

    @Test fun parseIssueOrPullRequestRefAcceptsNumberRepoAndLinkForms() {
        assertEquals(
            "owner/repo#12",
            parseIssueOrPullRequestRef("12", "owner", "repo")
                ?.let { "${it.owner}/${it.repo}#${it.number}" }
        )
        assertEquals(
            "owner/repo#12",
            parseIssueOrPullRequestRef("#12", "owner", "repo")
                ?.let { "${it.owner}/${it.repo}#${it.number}" }
        )
        assertEquals(
            "other/project#7",
            parseIssueOrPullRequestRef("other/project#7", "owner", "repo")
                ?.let { "${it.owner}/${it.repo}#${it.number}" }
        )
        assertEquals(
            "other/project#7",
            parseIssueOrPullRequestRef(
                "https://github.com/other/project/pull/7", "owner", "repo"
            )?.let { "${it.owner}/${it.repo}#${it.number}" }
        )
        assertEquals(
            "other/project#8",
            parseIssueOrPullRequestRef(
                "https://github.com/other/project/issues/8", "owner", "repo"
            )?.let { "${it.owner}/${it.repo}#${it.number}" }
        )
        assertNull(parseIssueOrPullRequestRef("not a reference", "owner", "repo"))
        assertNull(parseIssueOrPullRequestRef("0", "owner", "repo"))
        assertNull(parseIssueOrPullRequestRef("", "owner", "repo"))
    }

    @Test fun projectErrorMessageExplainsWritePermissionFailures() {
        val message = projectErrorMessage(
            RuntimeException("Resource not accessible by integration")
        )
        assertTrue(message.contains("write access to Projects"))
        assertTrue(message.contains("Resource not accessible by integration"))
        assertTrue(
            projectErrorMessage(RuntimeException("Could not resolve to a Repository"))
                .contains("could not find")
        )
    }
}
