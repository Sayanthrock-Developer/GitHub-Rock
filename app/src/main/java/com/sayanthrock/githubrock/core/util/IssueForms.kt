package com.sayanthrock.githubrock.core.util

enum class IssueFormFieldType { Markdown, Input, Textarea, Dropdown, Checkboxes }

data class IssueFormOption(val label: String, val required: Boolean = false)

data class IssueFormField(
    val id: String,
    val type: IssueFormFieldType,
    val label: String = "",
    val description: String = "",
    val placeholder: String = "",
    val value: String = "",
    val options: List<IssueFormOption> = emptyList(),
    val required: Boolean = false,
    val multiple: Boolean = false
)

data class IssueFormTemplate(
    val path: String,
    val name: String,
    val description: String = "",
    val title: String = "",
    val labels: List<String> = emptyList(),
    val assignees: List<String> = emptyList(),
    val fields: List<IssueFormField> = emptyList(),
    val markdownBody: String = ""
)

/**
 * Tolerant parser for GitHub issue forms (YAML files in .github/ISSUE_TEMPLATE) and
 * Markdown issue templates. It understands the documented subset GitHub
 * itself accepts for forms: markdown, input, textarea, dropdown and
 * checkboxes fields, required validation, labels and assignees. Unknown
 * keys are ignored rather than failing the whole template list.
 */
object IssueForms {
    fun parse(path: String, text: String): IssueFormTemplate? {
        val lower = path.lowercase()
        return when {
            lower.endsWith(".yml") || lower.endsWith(".yaml") -> parseYaml(path, text)
            lower.endsWith(".md") || lower.endsWith(".markdown") -> parseMarkdown(path, text)
            else -> null
        }
    }

    /** Returns blank_issues_enabled from config.yml, or null when unset. */
    fun blankIssuesEnabled(configText: String): Boolean? {
        for (raw in configText.lines()) {
            val line = raw.trim()
            if (line.startsWith("blank_issues_enabled:")) {
                return when (line.substringAfter(':').trim().lowercase()) {
                    "true", "yes" -> true
                    "false", "no" -> false
                    else -> null
                }
            }
        }
        return null
    }

    fun missingRequired(
        template: IssueFormTemplate,
        values: Map<String, String>,
        selected: Map<String, Set<String>>
    ): List<IssueFormField> = template.fields.filter { field ->
        when (field.type) {
            IssueFormFieldType.Markdown -> false
            IssueFormFieldType.Input, IssueFormFieldType.Textarea ->
                field.required && values[field.id].isNullOrBlank()
            IssueFormFieldType.Dropdown ->
                field.required && selected[field.id].isNullOrEmpty()
            IssueFormFieldType.Checkboxes -> {
                val chosen = selected[field.id].orEmpty()
                (field.required && chosen.isEmpty()) ||
                    field.options.any { it.required && it.label !in chosen }
            }
        }
    }

    /** Renders answers the way GitHub renders a submitted issue form. */
    fun renderBody(
        template: IssueFormTemplate,
        values: Map<String, String>,
        selected: Map<String, Set<String>>
    ): String {
        if (template.fields.isEmpty()) return template.markdownBody.trim()
        val out = StringBuilder()
        for (field in template.fields) {
            when (field.type) {
                IssueFormFieldType.Markdown -> Unit
                IssueFormFieldType.Input, IssueFormFieldType.Textarea -> {
                    val answer = values[field.id]?.trim().orEmpty()
                    out.append("### ").append(field.label.ifBlank { field.id }).append("\n\n")
                    out.append(answer.ifBlank { "_No response_" }).append("\n\n")
                }
                IssueFormFieldType.Dropdown -> {
                    val chosen = selected[field.id].orEmpty()
                    out.append("### ").append(field.label.ifBlank { field.id }).append("\n\n")
                    out.append(if (chosen.isEmpty()) "_No response_" else chosen.joinToString(", "))
                    out.append("\n\n")
                }
                IssueFormFieldType.Checkboxes -> {
                    val chosen = selected[field.id].orEmpty()
                    out.append("### ").append(field.label.ifBlank { field.id }).append("\n\n")
                    for (option in field.options) {
                        out.append(if (option.label in chosen) "- [X] " else "- [ ] ")
                            .append(option.label).append("\n")
                    }
                    out.append("\n")
                }
            }
        }
        return out.toString().trim()
    }

    private fun parseMarkdown(path: String, text: String): IssueFormTemplate? {
        val lines = text.lines()
        if (lines.firstOrNull()?.trim() != "---") return null
        val end = lines.drop(1).indexOfFirst { it.trim() == "---" }
        if (end < 0) return null
        val meta = mutableMapOf<String, String>()
        for (line in lines.subList(1, end + 1)) {
            val key = line.substringBefore(':', "").trim()
            if (key.isNotEmpty()) meta[key] = unquote(line.substringAfter(':', "").trim())
        }
        val name = meta["name"]?.takeIf { it.isNotBlank() } ?: return null
        return IssueFormTemplate(
            path = path,
            name = name,
            description = meta["about"].orEmpty(),
            title = meta["title"].orEmpty(),
            labels = splitList(meta["labels"].orEmpty()),
            assignees = splitList(meta["assignees"].orEmpty()),
            markdownBody = lines.drop(end + 2).joinToString("\n").trim()
        )
    }

    private class FieldBuilder {
        var type: IssueFormFieldType? = null
        var id: String = ""
        var label: String = ""
        var description: String = ""
        var placeholder: String = ""
        var value: String = ""
        var required: Boolean = false
        var multiple: Boolean = false
        val options = mutableListOf<IssueFormOption>()
        fun build(index: Int): IssueFormField? {
            val fieldType = type ?: return null
            return IssueFormField(
                id = id.ifBlank { "field-$index" },
                type = fieldType,
                label = label,
                description = description,
                placeholder = placeholder,
                value = value,
                options = options.toList(),
                required = required,
                multiple = multiple
            )
        }
    }

    private fun parseYaml(path: String, text: String): IssueFormTemplate? {
        val lines = text.lines()
        var name = ""
        var description = ""
        var title = ""
        var labels: List<String> = emptyList()
        var assignees: List<String> = emptyList()
        val fields = mutableListOf<IssueFormField>()
        var inBody = false
        var section = ""
        var current: FieldBuilder? = null
        var pendingOptionLabel: String? = null
        var pendingOptionRequired = false

        fun flushOption() {
            val label = pendingOptionLabel ?: return
            current?.options?.add(IssueFormOption(label, pendingOptionRequired))
            pendingOptionLabel = null
            pendingOptionRequired = false
        }
        fun flushField() {
            flushOption()
            current?.build(fields.size)?.let { fields.add(it) }
            current = null
            section = ""
        }

        var i = 0
        while (i < lines.size) {
            val raw = lines[i]
            val trimmed = raw.trim()
            val indent = raw.length - raw.trimStart().length
            i++
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue

            if (!inBody && indent == 0) {
                val key = trimmed.substringBefore(':', "").trim()
                val value = trimmed.substringAfter(':', "").trim()
                when (key) {
                    "name" -> name = unquote(value)
                    "description" -> description = unquote(value)
                    "title" -> title = unquote(value)
                    "labels" -> labels = splitList(value)
                    "assignees" -> assignees = splitList(value)
                    "body" -> inBody = true
                }
                continue
            }
            if (!inBody) {
                // Block list under labels:/assignees: at top level.
                if (trimmed.startsWith("- ")) {
                    val item = unquote(trimmed.removePrefix("- ").trim())
                    // Attach to whichever list was declared last and is empty-ish.
                    // GitHub forms normally use inline lists; this is a fallback.
                    if (labels.isEmpty()) labels = labels + item else assignees = assignees + item
                }
                continue
            }

            val typeMatch = Regex("""^-\s+type:\s*(.+)$""").find(trimmed)
            if (typeMatch != null) {
                flushField()
                current = FieldBuilder().apply {
                    type = when (unquote(typeMatch.groupValues[1].trim()).lowercase()) {
                        "markdown" -> IssueFormFieldType.Markdown
                        "input" -> IssueFormFieldType.Input
                        "textarea" -> IssueFormFieldType.Textarea
                        "dropdown" -> IssueFormFieldType.Dropdown
                        "checkboxes" -> IssueFormFieldType.Checkboxes
                        else -> null
                    }
                }
                continue
            }
            val field = current ?: continue
            val key = trimmed.substringBefore(':', "").trim()
            var value = trimmed.substringAfter(':', "").trim()

            if (section == "options" && trimmed.startsWith("-")) {
                flushOption()
                val item = trimmed.removePrefix("-").trim()
                if (item.startsWith("label:")) {
                    pendingOptionLabel = unquote(item.substringAfter(':').trim())
                } else if (item.isNotEmpty()) {
                    field.options.add(IssueFormOption(unquote(item)))
                }
                continue
            }
            if (section == "options" && key == "required" && pendingOptionLabel != null) {
                pendingOptionRequired = value.lowercase() in setOf("true", "yes")
                continue
            }

            if (value == "|" || value == ">" || value == "|-" || value == ">-") {
                val block = mutableListOf<String>()
                var blockIndent: Int? = null
                while (i < lines.size) {
                    val next = lines[i]
                    if (next.isBlank()) { block.add(""); i++; continue }
                    val nextIndent = next.length - next.trimStart().length
                    if (nextIndent <= indent) break
                    if (blockIndent == null) blockIndent = nextIndent
                    block.add(next.drop(minOf(blockIndent, nextIndent)))
                    i++
                }
                value = block.joinToString("\n").trim()
            } else {
                value = unquote(value)
            }

            when {
                key == "attributes" -> section = "attributes"
                key == "validations" -> section = "validations"
                key == "options" && section == "attributes" -> section = "options"
                key == "id" && section.isEmpty() -> field.id = value
                section == "attributes" && key == "label" -> field.label = value
                section == "attributes" && key == "description" -> field.description = value
                section == "attributes" && key == "placeholder" -> field.placeholder = value
                section == "attributes" && key == "value" -> field.value = value
                section == "attributes" && key == "multiple" ->
                    field.multiple = value.lowercase() in setOf("true", "yes")
                section == "validations" && key == "required" ->
                    field.required = value.lowercase() in setOf("true", "yes")
            }
        }
        flushField()
        if (name.isBlank()) return null
        return IssueFormTemplate(path, name, description, title, labels, assignees, fields)
    }

    private fun splitList(value: String): List<String> {
        val cleaned = value.trim().removeSurrounding("[", "]")
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split(',').map { unquote(it.trim()) }.filter { it.isNotEmpty() }
    }

    private fun unquote(value: String): String {
        val trimmed = value.trim()
        return when {
            trimmed.length >= 2 && trimmed.first() == '"' && trimmed.last() == '"' ->
                trimmed.drop(1).dropLast(1).replace("\\\"", "\"").replace("\\\\", "\\")
            trimmed.length >= 2 && trimmed.first() == '\'' && trimmed.last() == '\'' ->
                trimmed.drop(1).dropLast(1).replace("''", "'")
            else -> trimmed
        }
    }
}
