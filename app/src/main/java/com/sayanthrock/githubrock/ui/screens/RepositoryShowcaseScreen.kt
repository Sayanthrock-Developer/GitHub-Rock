package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.unit.DpOffset
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.SubcomposeAsyncImage
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.translation.GoogleTranslationService
import com.sayanthrock.githubrock.data.settings.AppLanguages
import com.sayanthrock.githubrock.core.util.MarkdownBlock
import com.sayanthrock.githubrock.core.util.MarkdownBlockKind
import com.sayanthrock.githubrock.core.util.MarkdownRenderer
import com.sayanthrock.githubrock.core.util.MarkdownTable
import com.sayanthrock.githubrock.core.util.ReadmeUrlResolver
import com.sayanthrock.githubrock.core.util.SyntaxTokenKind
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.RepositoryArtwork
import com.sayanthrock.githubrock.ui.theme.LocalCodeColors
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepositoryShowcaseScreen(
    repository: GitHubRepositoryModel?,
    onBack: () -> Unit,
    onOpenNativeLink: (String) -> Boolean = { false },
    viewModel: RepositoryShowcaseViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(repository) { viewModel.start(repository) }
    val displayedRepository = state.repository ?: repository
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(displayedRepository?.name ?: "Repository", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), "Back") } },
                actions = {
                    displayedRepository?.htmlUrl?.takeIf(String::isNotBlank)?.let { url ->
                        IconButton(onClick = { openHttpsBrowser(context, url) }) {
                            Icon(RockIcon.OpenInNew.vector(), "Open repository on GitHub")
                        }
                    }
                }
            )
        }
    ) { padding ->
        RepositoryShowcaseContent(
            repository = displayedRepository,
            readme = state.readme,
            loading = state.loading,
            readmeLoading = state.readmeLoading,
            error = state.error,
            readmeError = state.readmeError,
            onRetry = viewModel::retry,
            onOpenGitHub = { displayedRepository?.htmlUrl?.let { openHttpsBrowser(context, it) } },
            onOpenNativeLink = onOpenNativeLink,
            translationTarget = state.translationTarget,
            translatedBlocks = state.translatedBlocks,
            translationLoading = state.translationLoading,
            translationError = state.translationError,
            onTranslate = viewModel::translateReadme,
            onClearTranslation = viewModel::clearTranslation,
            modifier = Modifier.padding(padding)
        )
    }
}

@Composable
fun RepositoryShowcaseContent(
    repository: GitHubRepositoryModel?,
    readme: String?,
    loading: Boolean,
    readmeLoading: Boolean,
    error: String?,
    readmeError: String?,
    onRetry: () -> Unit,
    onOpenGitHub: () -> Unit,
    onOpenNativeLink: (String) -> Boolean = { false },
    translationTarget: String? = null,
    translatedBlocks: Map<Int, String> = emptyMap(),
    translationLoading: Boolean = false,
    translationError: String? = null,
    onTranslate: (List<MarkdownBlock>, String) -> Unit = { _, _ -> },
    onClearTranslation: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val blocks = remember(readme) { readme?.let(MarkdownRenderer::render).orEmpty() }
    val context = LocalContext.current
    var showTranslationPicker by remember { mutableStateOf(false) }
    val openLink: (String) -> Unit = remember(context, repository, onOpenNativeLink) {
        { raw ->
            val resolved = resolveReadmeUrl(raw, repository)
            val opened = resolved != null &&
                (onOpenNativeLink(resolved) || openReadmeExternalLink(context, resolved))
            if (!opened) {
                Toast.makeText(context, "This link cannot be opened", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val readmeListState = rememberLazyListState()
    LazyColumn(
        state = readmeListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (loading && repository == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        error?.let { message ->
            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(message, color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = onRetry) { Text(tr("Try again")) }
                    }
                }
            }
        }
        repository?.let { repo ->
            item { RepositoryIdentityHero(repo) }
            item { RepositoryDescriptionCard(repo) }
            item {
                Button(onClick = onOpenGitHub, modifier = Modifier.fillMaxWidth()) {
                    Icon(RockIcon.OpenInNew.vector(), null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Open on GitHub"))
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Text(tr("README.md"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        translationTarget?.let { "Translated with Google • $it" } ?: "Project documentation",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { showTranslationPicker = true }, enabled = readme != null && !translationLoading) {
                    Text(if (translationTarget == null) "Translate" else "Change")
                }
            }
        }
        if (translationLoading) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
        translationError?.let { message ->
            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Translation unavailable"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        translationTarget?.let { target ->
                            OutlinedButton(onClick = { onTranslate(blocks, target) }, enabled = !translationLoading) {
                                Text(tr("Retry"))
                            }
                        }
                    }
                }
            }
        }
        when {
            readmeLoading -> item { GlassCard { LinearProgressIndicator(Modifier.fillMaxWidth()) } }
            readme != null && blocks.isNotEmpty() -> {
                itemsIndexed(blocks, key = { index, _ -> index }) { index, block ->
                    RenderMarkdownBlock(block, openLink, repository, translatedBlocks[index] ?: block.text)
                }
            }
            readme != null -> item {
                GlassCard {
                    Text(tr("This README is empty."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            readmeError != null -> item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("Couldn't load README.md"), color = MaterialTheme.colorScheme.error)
                        Text(readmeError, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = onRetry) { Text(tr("Retry")) }
                    }
                }
            }
        }
    }
    if (showTranslationPicker) {
        TranslationPickerDialog(
            selectedLanguage = translationTarget,
            onDismiss = { showTranslationPicker = false },
            onSelect = { language ->
                if (language == null) onClearTranslation() else onTranslate(blocks, language)
                showTranslationPicker = false
            }
        )
    }
}

@Composable
private fun TranslationPickerDialog(
    selectedLanguage: String?,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit
) {
    val locales = androidx.compose.ui.platform.LocalConfiguration.current.locales
    val currentLocale = remember(locales) { if (locales.isEmpty) Locale.getDefault() else locales[0] }
    val appLanguages = remember(currentLocale) { AppLanguages.available(currentLocale) }
    val mlKitCodes = remember { GoogleTranslationService.supportedLanguages.map { it.code }.toSet() }
    val languages = remember(appLanguages, mlKitCodes) {
        appLanguages.filter { it.tag.substringBefore('-').lowercase() in mlKitCodes }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Translate README")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    tr("Google translation runs on-device after the language model is downloaded."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        TextButton(onClick = { onSelect(null) }, modifier = Modifier.fillMaxWidth()) {
                            Text(tr("Original"), modifier = Modifier.weight(1f))
                            if (selectedLanguage == null) Text(tr("✓"))
                        }
                    }
                    items(
                        languages,
                        key = { it.tag }
                    ) { language ->
                        val code = language.tag.substringBefore('-').lowercase()
                        TextButton(onClick = { onSelect(code) }, modifier = Modifier.fillMaxWidth()) {
                            Text(language.displayName, modifier = Modifier.weight(1f))
                            Text(language.tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (selectedLanguage == code) Text(tr("✓"))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close")) } }
    )
}

@Composable
internal fun RenderMarkdownBlock(
    block: MarkdownBlock,
    openLink: (String) -> Unit,
    repository: GitHubRepositoryModel?,
    displayText: String = block.text
) {
    val linkResolver: (String) -> String? = { raw -> resolveReadmeUrl(raw, repository) }
    when (block.kind) {
        MarkdownBlockKind.Heading -> {
            val style = when (block.level) {
                1 -> MaterialTheme.typography.headlineLarge
                2 -> MaterialTheme.typography.headlineMedium
                3 -> MaterialTheme.typography.headlineSmall
                4 -> MaterialTheme.typography.titleLarge
                5 -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.titleSmall
            }
            InlineMarkdownText(displayText, style.copy(fontWeight = FontWeight.Bold), openLink, linkResolver = linkResolver)
        }
        MarkdownBlockKind.Paragraph -> InlineMarkdownText(displayText, MaterialTheme.typography.bodyLarge, openLink, linkResolver = linkResolver)
        MarkdownBlockKind.Bullet -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (block.ordered) "${block.level}." else "•")
            InlineMarkdownText(displayText, MaterialTheme.typography.bodyLarge, openLink, Modifier.weight(1f), linkResolver)
        }
        MarkdownBlockKind.Task -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = if (block.checked) RockIcon.CheckBox.vector() else RockIcon.CheckBoxOutlineBlank.vector(),
                contentDescription = if (block.checked) "Completed task" else "Task"
            )
            InlineMarkdownText(displayText, MaterialTheme.typography.bodyLarge, openLink, Modifier.weight(1f), linkResolver)
        }
        MarkdownBlockKind.Quote -> Surface(
            shape = RoundedCornerShape(RockRadius.md),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            InlineMarkdownText(displayText, MaterialTheme.typography.bodyMedium, openLink, Modifier.padding(12.dp), linkResolver)
        }
        MarkdownBlockKind.Alert -> Surface(
            shape = RoundedCornerShape(RockRadius.md),
            color = MaterialTheme.colorScheme.secondaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("GitHub alert"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                InlineMarkdownText(displayText, MaterialTheme.typography.bodyMedium, openLink, linkResolver = linkResolver)
            }
        }
        MarkdownBlockKind.Code -> CodeBlock(block, repository)
        MarkdownBlockKind.Divider -> HorizontalDivider()
        MarkdownBlockKind.Image -> MarkdownImage(block.image, repository, openLink)
        MarkdownBlockKind.ImageRow -> MarkdownImageRow(block.imageRow, repository, openLink)
        MarkdownBlockKind.Details -> MarkdownDetails(block.details, openLink, repository)
        MarkdownBlockKind.Table -> ResponsiveMarkdownTable(block.table, openLink, linkResolver)
    }
}


@Composable
private fun showcaseSyntaxColor(kind: SyntaxTokenKind): Color {
    val colors = LocalCodeColors.current
    return when (kind) {
        SyntaxTokenKind.Keyword -> colors.keyword
        SyntaxTokenKind.String -> colors.string
        SyntaxTokenKind.Comment -> colors.comment
        SyntaxTokenKind.Number -> colors.number
        SyntaxTokenKind.Type -> colors.type
        SyntaxTokenKind.Tag -> colors.type
        SyntaxTokenKind.Attribute -> colors.property
        SyntaxTokenKind.Property -> colors.property
        SyntaxTokenKind.Markdown -> colors.keyword
    }
}

@Composable
private fun CodeBlock(block: MarkdownBlock, repository: GitHubRepositoryModel?) {
    val context = LocalContext.current
    val scroll = rememberSaveable(block.text, saver = androidx.compose.foundation.ScrollState.Saver) { androidx.compose.foundation.ScrollState(0) }
    val language = block.codeLanguage?.lowercase()?.substringBefore('-')?.substringBefore(' ') ?: "text"
    val fileName = when (language) {
        "kotlin", "kt" -> "README.kt"
        "java" -> "README.java"
        "python", "py" -> "README.py"
        "javascript", "js", "jsx" -> "README.js"
        "typescript", "ts", "tsx" -> "README.ts"
        "rust", "rs" -> "README.rs"
        "swift" -> "README.swift"
        "csharp", "cs" -> "README.cs"
        "ruby", "rb" -> "README.rb"
        "shell", "bash", "sh", "zsh" -> "README.sh"
        else -> "README.$language"
    }
    val spans = remember(fileName, block.text) { com.sayanthrock.githubrock.core.util.SyntaxHighlighter.highlight(fileName, block.text) }
    val annotated = AnnotatedString.Builder(block.text).apply {
        addStyle(SpanStyle(fontFamily = FontFamily.Monospace), 0, block.text.length)
        spans.forEach { span -> addStyle(SpanStyle(color = showcaseSyntaxColor(span.kind)), span.start, span.end) }
    }.toAnnotatedString()
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(block.codeLanguage ?: "Code", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("README code", block.text))
                }) {
                    Icon(RockIcon.Copy.vector(), null)
                    Spacer(Modifier.width(4.dp))
                    Text(tr("Copy"))
                }
            }
            SelectionContainer {
                Text(
                    annotated,
                    Modifier.fillMaxWidth().horizontalScroll(scroll),
                    softWrap = false,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}


/** All README screenshots, so tapping one opens a swipeable gallery. */
internal class ReadmeGalleryState(
    val images: List<com.sayanthrock.githubrock.core.util.ImageMetadata>,
    val open: (Int) -> Unit
)

internal val LocalReadmeGallery = compositionLocalOf<ReadmeGalleryState?> { null }

internal fun readmeGalleryImages(blocks: List<MarkdownBlock>): List<com.sayanthrock.githubrock.core.util.ImageMetadata> =
    blocks.flatMap { block ->
        when (block.kind) {
            MarkdownBlockKind.Image -> listOfNotNull(block.image)
            MarkdownBlockKind.ImageRow -> block.imageRow
            MarkdownBlockKind.Details -> readmeGalleryImages(block.details?.blocks.orEmpty())
            else -> emptyList()
        }
    }

/** Full-screen README screenshot gallery: swipe left/right for next/previous. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ReadmeGalleryViewer(
    images: List<com.sayanthrock.githubrock.core.util.ImageMetadata>,
    initialIndex: Int,
    repository: GitHubRepositoryModel?,
    onDismiss: () -> Unit
) {
    if (images.isEmpty()) return
    val context = LocalContext.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(0, images.lastIndex)) { images.size }
    val scope = rememberCoroutineScope()
    var zoomed by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            Box(Modifier.fillMaxSize()) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), userScrollEnabled = !zoomed) { page ->
                    val metadata = images[page]
                    val raw = if (dark) metadata.darkUrl ?: metadata.lightUrl ?: metadata.fallbackUrl
                              else metadata.lightUrl ?: metadata.darkUrl ?: metadata.fallbackUrl
                    val model = raw?.let { resolveReadmeUrl(it, repository, image = true) }
                    if (model == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(tr("Image unavailable"), color = Color.White)
                        }
                    } else {
                        var pageScale by remember(page) { mutableFloatStateOf(1f) }
                        var pageOffset by remember(page) { mutableStateOf(Offset.Zero) }
                        SubcomposeAsyncImage(
                            model = model,
                            contentDescription = metadata.alt.ifBlank { "README image" },
                            modifier = Modifier.fillMaxSize()
                                .pointerInput(page) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        pageScale = (pageScale * zoom).coerceIn(1f, 5f)
                                        pageOffset = if (pageScale <= 1f) Offset.Zero else pageOffset + pan
                                        zoomed = pageScale > 1f
                                    }
                                }
                                .pointerInput(page) {
                                    detectTapGestures(onDoubleTap = {
                                        if (pageScale > 1f) { pageScale = 1f; pageOffset = Offset.Zero; zoomed = false }
                                        else { pageScale = 2.5f; zoomed = true }
                                    })
                                }
                                .graphicsLayer(scaleX = pageScale, scaleY = pageScale, translationX = pageOffset.x, translationY = pageOffset.y),
                            contentScale = ContentScale.Fit,
                            loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) } },
                            error = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(tr("Image unavailable"), color = Color.White) } }
                        )
                    }
                }
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        .background(Color.Black.copy(alpha = .55f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) { Icon(RockIcon.Close.vector(), "Close image", tint = Color.White) }
                    Text(
                        images[pagerState.currentPage].alt.ifBlank { "README image" },
                        color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text("${pagerState.currentPage + 1} / ${images.size}", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Color.Black.copy(alpha = .55f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0)) } },
                        enabled = pagerState.currentPage > 0
                    ) { Text(tr("Previous"), color = Color.White) }
                    Text(tr("Swipe for next screenshot"), color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelMedium)
                    TextButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(images.lastIndex)) } },
                        enabled = pagerState.currentPage < images.lastIndex
                    ) { Text(tr("Next"), color = Color.White) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MarkdownImage(
    metadata: com.sayanthrock.githubrock.core.util.ImageMetadata?,
    repository: GitHubRepositoryModel?,
    onOpenLink: (String) -> Unit = {}
) {
    if (metadata == null) return
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // Follow the app's resolved theme (including forced Light/Dark), not the
    // system setting, so README artwork matches the surrounding UI.
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val raw = if (dark) metadata.darkUrl ?: metadata.lightUrl ?: metadata.fallbackUrl
              else metadata.lightUrl ?: metadata.darkUrl ?: metadata.fallbackUrl
    val model = raw?.let { resolveReadmeUrl(it, repository, image = true) }
    val link = metadata.linkUrl?.let { resolveReadmeUrl(it, repository) }
    var showViewer by remember(model) { mutableStateOf(false) }
    val gallery = LocalReadmeGallery.current
    val galleryIndex = gallery?.images?.indexOf(metadata) ?: -1
    var showMenu by remember(model) { mutableStateOf(false) }
    if (model == null) {
        Text(metadata.alt.ifBlank { "Unavailable image" }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Box(Modifier.fillMaxWidth()) {
        SubcomposeAsyncImage(
            model = model,
            contentDescription = metadata.alt.ifBlank { "README image" },
            modifier = Modifier.fillMaxWidth()
                .semantics {
                    contentDescription = metadata.alt.ifBlank { "README image" } +
                        if (link != null) ". Tap to open link, long-press for image options"
                        else ". Tap to zoom, long-press for copy and share"
                }
                .combinedClickable(
                    onClick = { if (link != null) onOpenLink(link) else if (gallery != null && galleryIndex >= 0) gallery.open(galleryIndex) else showViewer = true },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showMenu = true
                    }
                ),
            contentScale = ContentScale.Inside,
            loading = { Box(Modifier.fillMaxWidth().heightIn(min = 72.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } },
            error = {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(tr("Image unavailable"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (metadata.alt.isNotBlank()) {
                        Text(metadata.alt, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        )
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
                text = { Text(tr("View image")) },
                onClick = { showMenu = false; showViewer = true }
            )
            DropdownMenuItem(
                text = { Text(tr("Copy image URL")) },
                onClick = { showMenu = false; copyReadmeText(context, "README image URL", model) }
            )
            DropdownMenuItem(
                text = { Text(tr("Share image")) },
                onClick = {
                    showMenu = false
                    shareReadmeText(context, listOf(metadata.alt, model).filter { it.isNotBlank() }.joinToString("\n"))
                }
            )
            if (link != null) {
                DropdownMenuItem(
                    text = { Text(tr("Open link")) },
                    onClick = { showMenu = false; onOpenLink(link) }
                )
                DropdownMenuItem(
                    text = { Text(tr("Copy link")) },
                    onClick = { showMenu = false; copyReadmeText(context, "README link", link) }
                )
                DropdownMenuItem(
                    text = { Text(tr("Share link")) },
                    onClick = { showMenu = false; shareReadmeText(context, link) }
                )
            }
        }
    }
    if (showViewer) {
        ReadmeImageViewer(
            model = model,
            alt = metadata.alt,
            link = link,
            onDismiss = { showViewer = false }
        )
    }
}

@Composable
private fun ReadmeImageViewer(model: String, alt: String, link: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var scale by remember(model) { mutableFloatStateOf(1f) }
    var offset by remember(model) { mutableStateOf(Offset.Zero) }
    var attempt by remember(model) { mutableIntStateOf(0) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            Box(Modifier.fillMaxSize()) {
                key(attempt) {
                    SubcomposeAsyncImage(
                        model = model,
                        contentDescription = alt.ifBlank { "README image" },
                        modifier = Modifier.fillMaxSize()
                            .pointerInput(model) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 5f)
                                    offset = if (scale <= 1f) Offset.Zero else offset + pan
                                }
                            }
                            .pointerInput(model) {
                                detectTapGestures(onDoubleTap = {
                                    if (scale > 1f) {
                                        scale = 1f; offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                })
                            }
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            ),
                        contentScale = ContentScale.Fit,
                        loading = {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Color.White)
                            }
                        },
                        error = {
                            Column(
                                Modifier.fillMaxSize().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(tr("Image unavailable"), color = Color.White, fontWeight = FontWeight.Bold)
                                if (alt.isNotBlank()) Text(alt, color = Color.White.copy(alpha = .75f))
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { attempt++ }) { Text(tr("Retry")) }
                                    OutlinedButton(onClick = { copyReadmeText(context, "README image URL", model) }) {
                                        Text(tr("Copy URL"))
                                    }
                                }
                            }
                        }
                    )
                }
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        .background(Color.Black.copy(alpha = .55f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(RockIcon.Close.vector(), "Close image", tint = Color.White)
                    }
                    Text(
                        alt.ifBlank { "README image" },
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { copyReadmeText(context, "README image URL", model) }) {
                        Text(tr("Copy"), color = Color.White)
                    }
                    TextButton(onClick = {
                        shareReadmeText(context, listOf(alt, model).filter { it.isNotBlank() }.joinToString("\n"))
                    }) { Text(tr("Share"), color = Color.White) }
                    if (link != null) {
                        TextButton(onClick = { openReadmeExternalLink(context, link) }) {
                            Text(tr("Open link"), color = Color.White)
                        }
                    }
                }
                Text(
                    tr("Pinch to zoom • Double-tap to reset"),
                    color = Color.White.copy(alpha = .75f),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarkdownImageRow(
    images: List<com.sayanthrock.githubrock.core.util.ImageMetadata>,
    repository: GitHubRepositoryModel?,
    onOpenLink: (String) -> Unit = {}
) {
    if (images.size > 4) {
        // Contributor avatar / badge grids wrap instead of squeezing into
        // one row; each avatar keeps its own tap and long-press actions.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            images.forEach { metadata ->
                Box(Modifier.width(72.dp)) { MarkdownImage(metadata, repository, onOpenLink) }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            images.forEach { metadata -> Box(Modifier.weight(1f)) { MarkdownImage(metadata, repository, onOpenLink) } }
        }
    }
}

@Composable
private fun MarkdownDetails(details: com.sayanthrock.githubrock.core.util.DetailsMetadata?, openLink: (String) -> Unit, repository: GitHubRepositoryModel?) {
    if (details == null) return
    var expanded by remember(details.summary) { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(RockRadius.md), color = MaterialTheme.colorScheme.surfaceVariant, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth()) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Text(details.summary, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text(if (expanded) "⌃" else "⌄")
            }
            if (expanded) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    details.blocks.forEach { RenderMarkdownBlock(it, openLink, repository) }
                }
            }
        }
    }
}

internal fun copyReadmeText(context: Context, label: String, text: String) {
    if (text.isBlank()) return
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
}

internal fun shareReadmeText(context: Context, text: String) {
    if (text.isBlank()) return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(intent, "Share")
    if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
        .onFailure { Toast.makeText(context, "Unable to share", Toast.LENGTH_SHORT).show() }
}

@Composable
internal fun InlineMarkdownText(
    text: String,
    style: TextStyle,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    linkResolver: (String) -> String? = { it }
) {
    val context = LocalContext.current
    val linkColor = MaterialTheme.colorScheme.primary
    val resolvedStyle = if (style.color == Color.Unspecified) {
        style.copy(color = MaterialTheme.colorScheme.onSurface)
    } else {
        style
    }
    val annotated = remember(text, linkColor) { buildMarkdownAnnotatedString(text, linkColor) }
    var layout by remember(annotated) { mutableStateOf<TextLayoutResult?>(null) }
    // Partial selection with handles: long-press starts selection, drag the
    // handles to choose from where to where, then Copy/Share act on exactly
    // the selected portion via the custom text toolbar below.
    val toolbar = remember(context, annotated, linkResolver) { ReadmeSelectionToolbar(context, annotated, linkResolver) }
    CompositionLocalProvider(LocalTextToolbar provides toolbar) {
        Box(modifier) {
            SelectionContainer {
                Text(
                    text = annotated,
                    style = resolvedStyle,
                    onTextLayout = { layout = it },
                    modifier = Modifier.pointerInput(annotated, onOpenLink) {
                        detectTapGestures(
                            onTap = { position ->
                                val offset = layout?.getOffsetForPosition(position)
                                    ?: return@detectTapGestures
                                annotated.getStringAnnotations("URL", offset, offset)
                                    .firstOrNull()?.let { onOpenLink(it.item) }
                            }
                        )
                    }
                )
            }
            toolbar.Menu()
        }
    }
}

/**
 * Selection toolbar for README text: Copy and Share act on the selected
 * portion only. Share first copies the selection through the platform
 * callback, then shares that exact text via the Android share sheet.
 */
private class ReadmeSelectionToolbar(
    private val context: Context,
    private val annotated: AnnotatedString,
    private val linkResolver: (String) -> String?
) : TextToolbar {
    private var menuRect by mutableStateOf<Rect?>(null)
    private var onCopyRequested: (() -> Unit)? = null
    private var onSelectAllRequested: (() -> Unit)? = null

    override val status: TextToolbarStatus
        get() = if (menuRect != null) TextToolbarStatus.Shown else TextToolbarStatus.Hidden

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        menuRect = rect
        this.onCopyRequested = onCopyRequested
        this.onSelectAllRequested = onSelectAllRequested
    }

    override fun hide() {
        menuRect = null
        onCopyRequested = null
        onSelectAllRequested = null
    }

    @Composable
    fun Menu() {
        val rect = menuRect ?: return
        val density = LocalDensity.current
        val offset = with(density) {
            DpOffset(rect.left.toDp(), rect.bottom.toDp())
        }
        DropdownMenu(expanded = true, onDismissRequest = { hide() }, offset = offset) {
            DropdownMenuItem(
                text = { Text(tr("Copy")) },
                onClick = {
                    val copy = onCopyRequested
                    hide()
                    copy?.invoke()
                    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                }
            )
            DropdownMenuItem(
                text = { Text(tr("Share")) },
                onClick = {
                    val copy = onCopyRequested
                    hide()
                    copy?.invoke()
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val selected = clipboard?.primaryClip
                        ?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)?.coerceToText(context)?.toString()
                    if (!selected.isNullOrBlank()) {
                        // Selecting a whole link shares its resolved URL;
                        // any other selection shares the exact selected text.
                        val link = annotated.getStringAnnotations("URL", 0, annotated.length)
                            .firstOrNull { annotated.text.substring(it.start, it.end) == selected }
                            ?.item?.let(linkResolver)
                        shareReadmeText(context, link ?: selected)
                    } else {
                        Toast.makeText(context, "Unable to share", Toast.LENGTH_SHORT).show()
                    }
                }
            )
            DropdownMenuItem(
                text = { Text(tr("Select all")) },
                onClick = {
                    val selectAll = onSelectAllRequested
                    selectAll?.invoke()
                }
            )
        }
    }
}

private fun buildMarkdownAnnotatedString(text: String, linkColor: Color): AnnotatedString = buildAnnotatedString {
    val pattern = Regex(
        "(`)(?<code>[^`]+)\\1" +
            "|<a\\b[^>]*href\\s*=\\s*[\"'](?<href>[^\"']+)[\"'][^>]*>(?<htmlText>.*?)</a>" +
            "|!\\[(?<imgAlt>[^]]*)\\]\\(\\s*(?<imgUrl><[^>]+>|[^\\s)]+)(?:\\s+[\"'][^\"']*[\"'])?\\s*\\)" +
            "|\\[(?<linkText>[^]]+)\\]\\(\\s*(?<linkUrl><[^>]+>|[^\\s)]+)(?:\\s+[\"'][^\"']*[\"'])?\\s*\\)" +
            "|<(?<autoUrl>(?:https?://|mailto:)[^>\\s]+)>" +
            "|\\b(?<bareUrl>(?:https?://|www\\.)[^\\s<>()\\[\\]]+)" +
            "|\\b(?<email>[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})\\b" +
            "|(?<boldMark>\\*\\*|__)(?<bold>.+?)\\k<boldMark>" +
            "|(?<strikeMark>~~)(?<strike>.+?)\\k<strikeMark>" +
            "|(?<!\\*)\\*(?<italicStar>[^*]+)\\*(?!\\*)" +
            "|(?<!_)_(?<italicUnder>[^_]+)_(?!_)",
        RegexOption.IGNORE_CASE
    )
    fun appendLink(label: String, rawUrl: String) {
        val url = rawUrl.trim().removePrefix("<").removeSuffix(">")
        pushStringAnnotation("URL", url)
        withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) {
            append(MarkdownRenderer.cleanInline(label).ifBlank { url })
        }
        pop()
    }
    var cursor = 0
    pattern.findAll(text).forEach { match ->
        append(text.substring(cursor, match.range.first))
        // Group indices: 2 code, 3 href, 4 htmlText, 5 imgAlt, 6 imgUrl,
        // 7 linkText, 8 linkUrl, 9 autoUrl, 10 bareUrl, 11 email,
        // 13 bold, 15 strike, 16 italicStar, 17 italicUnder.
        val g = match.groupValues
        when {
            g[2].isNotEmpty() ->
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(g[2]) }
            g[3].isNotEmpty() -> appendLink(g[4], g[3])
            g[6].isNotEmpty() -> appendLink(g[5].ifBlank { "Image" }, g[6])
            g[8].isNotEmpty() -> appendLink(g[7], g[8])
            g[9].isNotEmpty() -> appendLink(g[9], g[9])
            g[10].isNotEmpty() -> {
                var url = g[10]
                var suffix = ""
                while (url.isNotEmpty() && url.last() in ".,;:!?") {
                    suffix = url.last() + suffix
                    url = url.dropLast(1)
                }
                appendLink(url, if (url.startsWith("www.", ignoreCase = true)) "https://$url" else url)
                append(suffix)
            }
            g[11].isNotEmpty() -> appendLink(g[11], "mailto:${g[11]}")
            g[13].isNotEmpty() ->
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(g[13]) }
            g[15].isNotEmpty() ->
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(g[15]) }
            g[16].isNotEmpty() ->
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[16]) }
            g[17].isNotEmpty() ->
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[17]) }
            else -> append(match.value)
        }
        cursor = match.range.last + 1
    }
    append(text.substring(cursor))
}

@Composable
private fun ResponsiveMarkdownTable(table: MarkdownTable?, openLink: (String) -> Unit, linkResolver: (String) -> String? = { it }) {
    if (table == null) return
    val width = 180.dp
    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Row { table.headers.forEach { MarkdownTableCell(it, width, true, openLink, linkResolver) } }
        table.rows.forEach { row ->
            Row { table.headers.indices.forEach { i -> MarkdownTableCell(row.getOrElse(i) { "" }, width, false, openLink, linkResolver) } }
        }
    }
}

@Composable
private fun MarkdownTableCell(text: String, width: Dp, header: Boolean, openLink: (String) -> Unit, linkResolver: (String) -> String? = { it }) {
    Surface(
        modifier = Modifier.width(width),
        color = if (header) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        InlineMarkdownText(
            text,
            MaterialTheme.typography.bodySmall.copy(fontWeight = if (header) FontWeight.Bold else FontWeight.Normal),
            openLink,
            Modifier.padding(10.dp),
            linkResolver
        )
    }
}

@Composable
private fun RepositoryIdentityHero(repository: GitHubRepositoryModel) {
    GlassCard(contentPadding = PaddingValues(0.dp)) {
        Column {
            RepositoryArtwork(repository, compact = false)
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(repository.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(repository.fullName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tr("Application"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RepositoryDescriptionCard(repository: GitHubRepositoryModel) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("About this project"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(repository.description ?: "This repository does not have a description yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal fun resolveReadmeUrl(url: String, repository: GitHubRepositoryModel?, image: Boolean = false): String? =
    ReadmeUrlResolver.resolve(
        rawUrl = url,
        owner = repository?.owner?.login,
        repository = repository?.name,
        defaultBranch = repository?.defaultBranch,
        image = image
    )

internal fun openReadmeExternalLink(context: Context, rawUrl: String): Boolean {
    val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
    val intent = when {
        uri.scheme.equals("https", true) && !uri.host.isNullOrBlank() && uri.userInfo == null ->
            Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
        uri.scheme.equals("mailto", true) ->
            Intent(Intent.ACTION_SENDTO, uri)
        else -> return false
    }
    if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(intent); true }.getOrDefault(false)
}

private fun openHttpsBrowser(context: Context, rawUrl: String): Boolean =
    openReadmeExternalLink(context, rawUrl)
