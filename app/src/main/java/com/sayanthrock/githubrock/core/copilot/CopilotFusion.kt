package com.sayanthrock.githubrock.core.copilot

/**
 * Copilot Fusion is GitHub's runtime model router/orchestrator in official
 * Copilot clients. It is not a single model and GitHub does not offer a
 * supported Android API for embedding Fusion in a third-party app, so
 * GitHub Rock stores the user's preferred Fusion effort and hands the actual
 * conversation to official Copilot instead of pretending to run it in-app.
 */
enum class CopilotModelChoice(
    val storedValue: String,
    val label: String,
    val description: String,
    val officialPickerInstruction: String
) {
    FusionStandard(
        storedValue = "fusion_standard",
        label = "Copilot Fusion · Standard",
        description = "Automatic model selection balancing cost, quality and latency for everyday work.",
        officialPickerInstruction = "In the official Copilot model picker, select Copilot Fusion, then Fusion Standard."
    ),
    FusionHigh(
        storedValue = "fusion_high",
        label = "Copilot Fusion · High",
        description = "Automatic routing with extra orchestration for substantial, well-scoped coding tasks.",
        officialPickerInstruction = "In the official Copilot model picker, select Copilot Fusion, then Fusion High."
    ),
    FusionMax(
        storedValue = "fusion_max",
        label = "Copilot Fusion · Max",
        description = "Automatic routing prioritising the most capable models for demanding reasoning.",
        officialPickerInstruction = "In the official Copilot model picker, select Copilot Fusion, then Fusion Max."
    ),
    OfficialModelPicker(
        storedValue = "official_picker",
        label = "Choose a model in official Copilot",
        description = "Specific models depend on your Copilot plan and organisation policies, so choose from the live official list.",
        officialPickerInstruction = "In the official Copilot model picker, select the specific model available to your account."
    );

    companion object {
        fun fromStored(value: String?): CopilotModelChoice =
            entries.firstOrNull { it.storedValue == value || it.name == value } ?: FusionStandard
    }
}

const val OFFICIAL_COPILOT_URL = "https://github.com/copilot"
const val COPILOT_FUSION_FEATURE_URL = "https://github.com/features/copilot"

fun copilotPromptForClipboard(prompt: String): String = prompt.trim()

fun copilotChoiceSummary(choice: CopilotModelChoice): String =
    "${choice.label}: ${choice.officialPickerInstruction}"
