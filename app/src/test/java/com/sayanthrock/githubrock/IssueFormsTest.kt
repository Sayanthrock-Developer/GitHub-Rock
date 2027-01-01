package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.util.IssueFormFieldType
import com.sayanthrock.githubrock.core.util.IssueForms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueFormsTest {
    private val form = """
        name: Bug report
        description: Create a report to help us improve
        title: "[Bug]: "
        labels: ["bug", "triage"]
        assignees: octocat
        body:
          - type: markdown
            attributes:
              value: |
                Thanks for taking the time to fill out this bug report!
          - type: textarea
            id: what-happened
            attributes:
              label: What happened?
              description: Also tell us, what did you expect to happen?
              placeholder: Tell us what you see!
            validations:
              required: true
          - type: dropdown
            id: version
            attributes:
              label: Version
              options:
                - 1.0.2
                - 1.0.3
            validations:
              required: true
          - type: checkboxes
            id: terms
            attributes:
              label: Code of Conduct
              options:
                - label: I agree to follow this project's Code of Conduct
                  required: true
    """.trimIndent()

    @Test fun parsesYamlIssueForm() {
        val template = IssueForms.parse(".github/ISSUE_TEMPLATE/bug.yml", form)!!
        assertEquals("Bug report", template.name)
        assertEquals("[Bug]: ", template.title)
        assertEquals(listOf("bug", "triage"), template.labels)
        assertEquals(listOf("octocat"), template.assignees)
        assertEquals(4, template.fields.size)
        assertEquals(IssueFormFieldType.Markdown, template.fields[0].type)
        assertTrue(template.fields[0].value.contains("Thanks for taking"))
        assertEquals("what-happened", template.fields[1].id)
        assertTrue(template.fields[1].required)
        assertEquals(listOf("1.0.2", "1.0.3"), template.fields[2].options.map { it.label })
        assertTrue(template.fields[3].options.single().required)
    }

    @Test fun requiredValidationAndRendering() {
        val template = IssueForms.parse("bug.yml", form)!!
        val missing = IssueForms.missingRequired(template, emptyMap(), emptyMap())
        assertEquals(listOf("what-happened", "version", "terms"), missing.map { it.id })
        val body = IssueForms.renderBody(
            template,
            mapOf("what-happened" to "It crashed"),
            mapOf(
                "version" to setOf("1.0.3"),
                "terms" to setOf("I agree to follow this project's Code of Conduct")
            )
        )
        assertTrue(body.contains("### What happened?\n\nIt crashed"))
        assertTrue(body.contains("### Version\n\n1.0.3"))
        assertTrue(body.contains("- [X] I agree"))
        assertTrue(IssueForms.missingRequired(
            template,
            mapOf("what-happened" to "x"),
            mapOf("version" to setOf("1.0.3"), "terms" to setOf("I agree to follow this project's Code of Conduct"))
        ).isEmpty())
    }

    @Test fun parsesMarkdownTemplateAndConfig() {
        val md = """
            ---
            name: Feature request
            about: Suggest an idea
            title: ''
            labels: enhancement
            assignees: ''
            ---
            **Is your feature request related to a problem?**
        """.trimIndent()
        val template = IssueForms.parse(".github/ISSUE_TEMPLATE/feature.md", md)!!
        assertEquals("Feature request", template.name)
        assertEquals(listOf("enhancement"), template.labels)
        assertTrue(template.markdownBody.contains("related to a problem"))
        assertEquals(false, IssueForms.blankIssuesEnabled("blank_issues_enabled: false"))
        assertNull(IssueForms.blankIssuesEnabled("contact_links: []"))
        assertFalse(IssueForms.parse("config.yml", "blank_issues_enabled: false")?.name == "x")
    }
}
