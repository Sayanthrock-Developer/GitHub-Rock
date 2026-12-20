package com.sayanthrock.githubrock.ui.screens

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.sayanthrock.githubrock.ui.components.GlassCard

@Composable
fun RepositoryDesktopSection(defaultBranch: String, onOpenUrl: (String) -> Unit) {
    GlassCard { Text("Branches & commits ($defaultBranch)") }
}
