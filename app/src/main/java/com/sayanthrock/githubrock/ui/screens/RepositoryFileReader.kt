package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.core.util.MarkdownBlockKind
import com.sayanthrock.githubrock.core.util.MarkdownRenderer

enum class RepositoryFileKind { Markdown, Code, Text, Image, Binary }

fun repositoryFileKind(path: String): RepositoryFileKind {
    val name = path.substringAfterLast('/').lowercase()
    val ext = name.substringAfterLast('.', "")
    return when {
        ext in setOf("md", "markdown", "mdx") -> RepositoryFileKind.Markdown
        ext in setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "svg", "ico", "avif") -> RepositoryFileKind.Image
        ext in setOf(
            "kt", "kts", "java", "xml", "json", "yaml", "yml", "gradle", "toml", "js", "jsx",
            "ts", "tsx", "css", "scss", "html", "py", "rb", "go", "rs", "c", "cpp", "h", "hpp",
            "sh", "bat", "ps1", "sql", "swift", "php", "cs", "dart", "lua", "pl", "r", "scala"
        ) -> RepositoryFileKind.Code
        ext in setOf("txt", "properties", "cfg", "ini", "conf", "log", "csv", "tsv", "gitignore", "gitattributes", "editorconfig", "env", "lock", "diff", "patch") ||
            name in setOf("license", "dockerfile", "makefile", "gradlew", "notice", "authors", "changelog", ".gitignore", ".gitattributes", ".editorconfig", ".env") ->
            RepositoryFileKind.Text
        else -> RepositoryFileKind.Binary
    }
}

fun isReadableRepositoryFile(path: String): Boolean =
    repositoryFileKind(path) != RepositoryFileKind.Binary

/**
 * Full in-app page for one repository file. Tapping a file opens this
 * directly: markdown rendered, code/text readable with line numbers,
 * images shown, binary files explained with a download option. No website.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepositoryFileReaderPage(
    path: String,
    content: String?,
    rawUrl: String?,
    sizeBytes: Long,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null
) {
    val kind = remember(path) { repositoryFileKind(path) }
    val clipboard = LocalClipboardManager.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(path.substringAfterLast('/'), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(path, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (onEdit != null && content != null) {
                        TextButton(onClick = onEdit) { Text(tr("Edit file")) }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (content != null) {
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(content)) }) { Text(tr("Copy file")) }
                    }
                    if (onDownload != null && rawUrl != null) {
                        OutlinedButton(onClick = onDownload) { Text(tr("Download raw file")) }
                    }
                }
                Spacer(Modifier.size(4.dp))
                Text("$sizeBytes bytes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when {
                loading -> item { Text(tr("Opening file…")) }
                error != null -> item { Text(error, color = MaterialTheme.colorScheme.error) }
                kind == RepositoryFileKind.Image && rawUrl != null -> item {
                    AsyncImage(
                        model = rawUrl,
                        contentDescription = path,
                        modifier = Modifier.fillMaxWidth(),
                        contentScale = ContentScale.FillWidth
                    )
                }
                content == null -> item {
                    Text(tr("Preview is not available for this file type in GitHub Rock. Download the file to open it."))
                }
                kind == RepositoryFileKind.Markdown -> {
                    val blocks = MarkdownRenderer.render(content)
                    itemsIndexed(blocks) { _, block ->
                        ReadableMarkdownBlock(block, rawUrl)
                    }
                }
                else -> {
                    val lines = content.lines()
                    itemsIndexed(lines) { index, line ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(
                                (index + 1).toString(),
                                modifier = Modifier.width(44.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                            SelectionContainer {
                                Text(
                                    line.ifEmpty { " " },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun ReadableMarkdownBlock(block: com.sayanthrock.githubrock.core.util.MarkdownBlock, rawUrl: String?) {
    val clean = MarkdownRenderer.cleanInline(block.text)
    when (block.kind) {
        MarkdownBlockKind.Heading -> SelectionContainer {
            Text(clean, style = when (block.level) {
                1 -> MaterialTheme.typography.headlineMedium
                2 -> MaterialTheme.typography.headlineSmall
                else -> MaterialTheme.typography.titleLarge
            }, fontWeight = FontWeight.Bold)
        }
        MarkdownBlockKind.Code -> SelectionContainer {
            Text(block.text, fontFamily = FontFamily.Monospace, fontSize = 13.sp, softWrap = false, modifier = Modifier.horizontalScroll(rememberScrollState()))
        }
        MarkdownBlockKind.Divider -> HorizontalDivider()
        MarkdownBlockKind.Bullet -> SelectionContainer {
            Text((if (block.ordered) "${block.level}.  " else "•  ") + clean, style = MaterialTheme.typography.bodyLarge)
        }
        MarkdownBlockKind.Task -> SelectionContainer {
            Text((if (block.checked) "☑  " else "☐  ") + clean, style = MaterialTheme.typography.bodyLarge)
        }
        MarkdownBlockKind.Quote, MarkdownBlockKind.Alert -> SelectionContainer {
            Text(clean, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MarkdownBlockKind.Image -> {
            val url = resolveRepositoryRawUrl(block.url, rawUrl)
            if (url != null) AsyncImage(model = url, contentDescription = block.text, modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
            else if (block.text.isNotBlank()) Text(block.text, style = MaterialTheme.typography.bodyLarge)
        }
        MarkdownBlockKind.ImageRow -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            block.imageRow.forEach { image ->
                val url = resolveRepositoryRawUrl(image.fallbackUrl, rawUrl)
                if (url != null) AsyncImage(model = url, contentDescription = image.alt, modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                else if (image.alt.isNotBlank()) Text(image.alt, style = MaterialTheme.typography.bodyLarge)
            }
        }
        MarkdownBlockKind.Table -> block.table?.let { table ->
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    table.headers.forEach { Text(MarkdownRenderer.cleanInline(it), modifier = Modifier.width(120.dp), fontWeight = FontWeight.Bold) }
                }
                HorizontalDivider()
                table.rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        row.forEach { Text(MarkdownRenderer.cleanInline(it), modifier = Modifier.width(120.dp)) }
                    }
                }
            }
        }
        MarkdownBlockKind.Details -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(MarkdownRenderer.cleanInline(block.details?.summary ?: block.text), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            block.details?.blocks?.forEach { ReadableMarkdownBlock(it, rawUrl) }
        }
        else -> if (clean.isNotBlank()) SelectionContainer { Text(clean, style = MaterialTheme.typography.bodyLarge) }
    }
}

internal fun resolveRepositoryRawUrl(url: String?, rawUrl: String?): String? {
    val clean = url?.trim()?.takeIf(String::isNotBlank) ?: return null
    if (clean.startsWith("http://") || clean.startsWith("https://") || clean.startsWith("data:")) return clean
    val base = rawUrl?.substringBeforeLast('/', "")?.takeIf(String::isNotBlank) ?: return clean
    return base + "/" + clean.removePrefix("./").removePrefix("/")
}
