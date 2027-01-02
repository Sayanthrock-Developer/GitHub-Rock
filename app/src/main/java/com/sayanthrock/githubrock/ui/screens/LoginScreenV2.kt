package com.sayanthrock.githubrock.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sayanthrock.githubrock.R
import com.sayanthrock.githubrock.core.model.DeviceCodeResponse
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.auth.ClassicTokenCreation
import com.sayanthrock.githubrock.ui.DeviceAuthState
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.ExpressiveActionButton
import com.sayanthrock.githubrock.ui.components.ExpressiveButtonVariant
import com.sayanthrock.githubrock.ui.components.ExpressiveIconButton
import com.sayanthrock.githubrock.ui.components.ExpressiveInlinePillButton
import com.sayanthrock.githubrock.ui.components.ExpressiveLayer
import com.sayanthrock.githubrock.ui.components.ExpressiveLayerTray
import com.sayanthrock.githubrock.ui.components.ExpressiveLayoutScale
import com.sayanthrock.githubrock.ui.components.ExpressivePopIcon
import com.sayanthrock.githubrock.ui.components.ExpressivePulseDot
import com.sayanthrock.githubrock.ui.components.ExpressiveSegmentedRow
import com.sayanthrock.githubrock.ui.components.ExpressiveTextAction
import com.sayanthrock.githubrock.ui.components.ExpressiveWaveEntrance
import com.sayanthrock.githubrock.ui.components.expressiveLayerBorder
import com.sayanthrock.githubrock.ui.components.expressiveOrbitRim
import com.sayanthrock.githubrock.ui.components.expressiveRadarWaves
import com.sayanthrock.githubrock.ui.components.expressiveShimmerSweep
import com.sayanthrock.githubrock.ui.components.pressNudgeX
import com.sayanthrock.githubrock.ui.components.rememberExpressiveAmbientEnabled
import com.sayanthrock.githubrock.ui.components.rememberExpressiveLayoutScale
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.motion.LocalRockMotion
import com.sayanthrock.githubrock.ui.motion.RockMotion
import com.sayanthrock.githubrock.ui.motion.RockScreenTransition
import com.sayanthrock.githubrock.ui.theme.LocalLiquidGlass
import com.sayanthrock.githubrock.ui.theme.RockBorderWidth
import com.sayanthrock.githubrock.ui.theme.RockElevation
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.rockSurfaceColor
import com.sayanthrock.githubrock.ui.theme.tabular
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class LoginScreenStage {
    Welcome, Token, BrowserAuth, DeviceCode, Error
}

/**
 * Full-screen Material 3 Expressive (2027) animation-first login.
 *
 * Combines living draw-phase ambient choreography (breathing halo, rotating
 * specular orbit rim, radar waves, countdown bar, shimmer CTAs), interactive
 * tap-to-spin hero badge, fluid wave entrances, direction-aware stage swaps,
 * 5-level concentric tonal layering and spring click-burst controls — while
 * staying fixed full-screen with zero scrolling and honouring reduce motion.
 */
private fun copyVerificationCode(context: Context, userCode: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("GitHub verification code", userCode)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
    }
    clipboard.setPrimaryClip(clip)
}

@Composable
fun LoginScreenV2(
    configured: Boolean,
    loading: Boolean,
    auth: DeviceAuthState,
    onLogin: () -> Unit,
    onDeviceCodeLogin: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    onCheckAuthorization: () -> Unit,
    onGuest: () -> Unit,
    onBrowserLogin: () -> Unit = onLogin,
    browserLoginConfigured: Boolean = false,
    onCancelBrowserLogin: () -> Unit = {},
    onTokenLogin: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val code = auth.code
    val authorizationUrl = auth.authorizationUrl
    var copiedDeviceCode by remember { mutableStateOf<String?>(null) }
    var manualCopied by remember { mutableStateOf(false) }
    var remainingSeconds by remember { mutableStateOf(0L) }
    var tokenExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(code?.deviceCode) {
        val deviceCode = code?.deviceCode ?: return@LaunchedEffect
        manualCopied = false
        if (copiedDeviceCode == deviceCode) return@LaunchedEffect
        val userCode = code.userCode.takeIf(String::isNotBlank) ?: return@LaunchedEffect
        copyVerificationCode(context, userCode)
        copiedDeviceCode = deviceCode
    }

    LaunchedEffect(code?.deviceCode, code?.expiresIn) {
        val current = code ?: run { remainingSeconds = 0L; return@LaunchedEffect }
        val deadline = System.currentTimeMillis() + current.expiresIn.coerceAtLeast(0) * 1_000L
        while (true) {
            val remaining = ((deadline - System.currentTimeMillis()) / 1_000L).coerceAtLeast(0L)
            remainingSeconds = remaining
            if (remaining == 0L) break
            delay(1_000L)
        }
    }

    val stage = when {
        authorizationUrl != null -> LoginScreenStage.BrowserAuth
        code != null -> LoginScreenStage.DeviceCode
        auth.error != null -> LoginScreenStage.Error
        tokenExpanded -> LoginScreenStage.Token
        else -> LoginScreenStage.Welcome
    }

    BackHandler(enabled = stage != LoginScreenStage.Welcome) {
        when (stage) {
            LoginScreenStage.Token -> tokenExpanded = false
            LoginScreenStage.DeviceCode, LoginScreenStage.BrowserAuth, LoginScreenStage.Error ->
                onCancelBrowserLogin()
            LoginScreenStage.Welcome -> Unit
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
    ) {
        val fontScale = LocalDensity.current.fontScale
        val scale = remember(maxWidth, maxHeight, fontScale) {
            rememberExpressiveLayoutScale(maxWidth, maxHeight, fontScale)
        }

        RockScreenTransition(
            targetState = stage,
            forward = stage != LoginScreenStage.Welcome,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = scale.contentMaxWidth)
                .align(Alignment.Center)
                .padding(horizontal = scale.gutter, vertical = scale.verticalPad)
        ) { currentStage ->
            when (currentStage) {
                LoginScreenStage.Welcome -> WelcomeStage(
                    configured = configured,
                    loading = loading,
                    status = auth.status,
                    browserLoginConfigured = browserLoginConfigured,
                    scale = scale,
                    onDeviceCodeLogin = onDeviceCodeLogin,
                    onBrowserLogin = onBrowserLogin,
                    onOpenToken = { tokenExpanded = true },
                    onGuest = onGuest
                )
                LoginScreenStage.Token -> TokenStage(
                    loading = loading,
                    scale = scale,
                    onTokenLogin = onTokenLogin,
                    onOpenGitHubUrl = onOpenGitHubUrl,
                    onBack = { tokenExpanded = false },
                    onGuest = onGuest
                )
                LoginScreenStage.BrowserAuth -> if (authorizationUrl != null) {
                    BrowserAuthorizationStage(
                        authorizationUrl = authorizationUrl,
                        status = auth.status,
                        scale = scale,
                        onOpen = onOpenGitHubUrl,
                        onRestart = onBrowserLogin,
                        onCancel = onCancelBrowserLogin
                    )
                }
                LoginScreenStage.DeviceCode -> if (code != null) {
                    DeviceCodeStage(
                        code = code,
                        loading = loading,
                        status = auth.status,
                        copied = copiedDeviceCode == code.deviceCode || manualCopied,
                        remainingSeconds = remainingSeconds,
                        scale = scale,
                        onCopyCode = {
                            copyVerificationCode(context, code.userCode)
                            manualCopied = true
                        },
                        onCheckAuthorization = onCheckAuthorization,
                        onOpenGitHubUrl = onOpenGitHubUrl,
                        onRestart = onDeviceCodeLogin,
                        onCancel = onCancelBrowserLogin,
                        onGuest = onGuest
                    )
                }
                LoginScreenStage.Error -> ErrorStage(
                    message = auth.error.orEmpty(),
                    scale = scale,
                    onRetry = when {
                        auth.retryWithToken -> onCancelBrowserLogin
                        auth.retryWithBrowser && browserLoginConfigured -> onBrowserLogin
                        else -> onDeviceCodeLogin
                    },
                    onBackToOptions = onCancelBrowserLogin
                )
            }
        }
    }
}

@Composable
private fun BrandHero(scale: ExpressiveLayoutScale) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f
    val isAmoled = colors.background == Color.Black
    val ambient = rememberExpressiveAmbientEnabled()
    val showHalo = !scale.compactHeight && !LocalLiquidGlass.current && !isAmoled
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    // Playful tap-to-spin-bounce interaction on the hero logo mark
    val tapSpin = remember { Animatable(0f) }
    val tapBounce = remember { Animatable(1f) }
    val heroInteraction = remember { MutableInteractionSource() }

    // Continuous living aura & subtle breathing motion (draw/layer phase only)
    val transition = if (ambient && !scale.compactHeight) {
        rememberInfiniteTransition(label = "heroAmbient")
    } else {
        null
    }
    val driftPhase = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heroDrift"
    )
    val breathScale = transition?.animateFloat(
        initialValue = 1f,
        targetValue = 1.032f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heroBreath"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val haloSize = if (scale.spacious) 156.dp else 124.dp
        val ringCorner = if (scale.compactHeight) RockRadius.md else RockRadius.lg + 6.dp
        val badgeCorner = if (scale.compactHeight) RockRadius.md else RockRadius.lg

        Box(
            contentAlignment = Alignment.Center,
            modifier = if (showHalo) {
                Modifier
                    .size(haloSize)
                    .drawBehind {
                        val p = driftPhase?.value ?: 0.5f
                        val sway = sin(p * PI.toFloat()) * size.minDimension * 0.08f
                        val pulse = 0.88f + p * 0.16f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    colors.primary.copy(alpha = (if (isDark) 0.30f else 0.18f) * pulse),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.44f + sway, size.height * 0.46f - sway * 0.5f),
                                radius = size.minDimension * 0.50f
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    colors.tertiary.copy(alpha = (if (isDark) 0.16f else 0.10f) * pulse),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.62f - sway, size.height * 0.58f + sway * 0.4f),
                                radius = size.minDimension * 0.42f
                            )
                        )
                    }
            } else {
                Modifier
            }
        ) {
            // Outer concentric orbit ring with rotating sweep specular rim
            Surface(
                modifier = Modifier
                    .size(scale.heroBadgeSize + if (scale.compactHeight) 0.dp else 12.dp)
                    .graphicsLayer {
                        val b = breathScale?.value ?: 1f
                        val s = b * tapBounce.value
                        scaleX = s
                        scaleY = s
                    }
                    .then(
                        if (scale.compactHeight) Modifier else Modifier.expressiveOrbitRim(
                            primary = colors.primary,
                            tertiary = colors.tertiary,
                            cornerRadius = ringCorner,
                            enabled = !isAmoled
                        )
                    )
                    .clickable(
                        interactionSource = heroInteraction,
                        indication = null
                    ) {
                        runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        if (ambient) {
                            scope.launch {
                                launch {
                                    tapSpin.snapTo(0f)
                                    tapSpin.animateTo(360f, spring(dampingRatio = 0.58f, stiffness = 240f))
                                }
                                launch {
                                    tapBounce.snapTo(0.84f)
                                    tapBounce.animateTo(1f, spring(dampingRatio = 0.44f, stiffness = 380f))
                                }
                            }
                        }
                    },
                shape = RoundedCornerShape(ringCorner),
                color = if (scale.compactHeight) Color.Transparent else colors.primary.copy(alpha = if (isDark) 0.08f else 0.06f),
                border = if (scale.compactHeight) null else BorderStroke(
                    RockBorderWidth,
                    colors.primary.copy(alpha = if (isDark) 0.16f else 0.12f)
                )
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = if (scale.compactHeight) Modifier else Modifier.padding(6.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(scale.heroBadgeSize)
                            .expressiveShimmerSweep(
                                enabled = !scale.compactHeight && !isAmoled,
                                cornerRadiusDp = badgeCorner,
                                tint = colors.onPrimaryContainer,
                                durationMillis = 4600,
                                peakAlpha = 0.18f
                            ),
                        shape = RoundedCornerShape(badgeCorner),
                        color = colors.primaryContainer,
                        border = expressiveLayerBorder(ExpressiveLayer.Elevated, highlighted = true),
                        shadowElevation = if (isAmoled || scale.compactHeight) RockElevation.flat else RockElevation.raised
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_github_mark),
                                contentDescription = tr("GitHub Rock"),
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier
                                    .size(
                                        when {
                                            scale.compactHeight -> 28.dp
                                            scale.spacious -> 42.dp
                                            else -> 36.dp
                                        }
                                    )
                                    .graphicsLayer { rotationZ = tapSpin.value }
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(if (scale.compactHeight) RockSpacing.xs else RockSpacing.sm))

        Text(
            tr("GitHub Rock"),
            style = when {
                scale.compactHeight || scale.narrow -> MaterialTheme.typography.headlineMedium
                scale.spacious -> MaterialTheme.typography.displayLarge
                else -> MaterialTheme.typography.displayMedium
            },
            color = colors.onBackground,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.semantics { heading() }
        )

        Spacer(Modifier.height(RockSpacing.xxs))

        Text(
            tr("Your GitHub. Your style."),
            style = if (scale.compactHeight) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (!scale.compactHeight) {
            Spacer(Modifier.height(RockSpacing.sm))
            Surface(
                shape = RoundedCornerShape(RockRadius.pill),
                color = rockSurfaceColor(RockSurfaceRole.Elevated),
                border = expressiveLayerBorder(ExpressiveLayer.Elevated)
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = RockSpacing.sm + 2.dp,
                        vertical = RockSpacing.xxs + 2.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs + 2.dp)
                ) {
                    ExpressivePulseDot(color = colors.primary, size = 6.dp)
                    Text(
                        tr("Password-free GitHub sign-in"),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private data class LoginOptionSpec(
    val icon: RockIcon,
    val title: String,
    val subtitle: String,
    val description: String,
    val highlighted: Boolean,
    val enabled: Boolean,
    val onClick: () -> Unit
)

@Composable
private fun WelcomeStage(
    configured: Boolean,
    loading: Boolean,
    status: String?,
    browserLoginConfigured: Boolean,
    scale: ExpressiveLayoutScale,
    onDeviceCodeLogin: () -> Unit,
    onBrowserLogin: () -> Unit,
    onOpenToken: () -> Unit,
    onGuest: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val options = buildList {
        // Primary route: one-time-code Device Flow. The browser route can
        // land on GitHub's username/password (and one-time-password)
        // sign-in page when the browser has no GitHub session, which left
        // users stuck even though the app itself was working. Approving a
        // one-time code returns to the app automatically by polling.
        add(
            LoginOptionSpec(
                icon = RockIcon.Security,
                title = tr("Continue with GitHub"),
                subtitle = tr("Approve with a one-time code"),
                description = "Continue with GitHub with a one-time code",
                highlighted = configured,
                enabled = configured && !loading,
                onClick = onDeviceCodeLogin
            )
        )
        // Optional browser OAuth, only when configured so it can never
        // appear as a dead option. Labelled honestly: GitHub may ask for
        // the account password or a one-time password in the browser.
        if (browserLoginConfigured) {
            add(
                LoginOptionSpec(
                    icon = RockIcon.OpenInBrowser,
                    title = tr("Browser sign-in"),
                    subtitle = tr("GitHub may ask for password or one-time password"),
                    description = "Sign in in browser",
                    highlighted = !configured,
                    enabled = !loading,
                    onClick = onBrowserLogin
                )
            )
        }
        add(
            LoginOptionSpec(
                icon = RockIcon.Lock,
                title = tr("Personal access token"),
                subtitle = tr("Paste a token created on GitHub"),
                description = "Sign in with a personal access token",
                highlighted = false,
                enabled = !loading,
                onClick = onOpenToken
            )
        )
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!scale.compactHeight) {
            Spacer(Modifier.weight(if (scale.spacious) 0.72f else 0.45f))
        }

        ExpressiveWaveEntrance(index = 0) {
            BrandHero(scale = scale)
        }

        if (!scale.compactHeight) {
            Spacer(Modifier.weight(1f))
        } else {
            Spacer(Modifier.height(scale.sectionGap))
        }

        ExpressiveWaveEntrance(index = 1, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = RockSpacing.xxs),
                verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
            ) {
                Text(
                    tr("Application Login"),
                    style = if (scale.compactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    tr("Sign in securely with GitHub. GitHub Rock never asks for your GitHub password."),
                    style = if (scale.compactHeight) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = if (scale.compactHeight) 2 else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (loading && !status.isNullOrBlank()) {
            Spacer(Modifier.height(RockSpacing.xs))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RockRadius.md),
                color = colors.primaryContainer.copy(alpha = 0.72f),
                border = expressiveLayerBorder(ExpressiveLayer.Elevated, highlighted = true)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                ) {
                    AppLoadingIndicator(compact = true)
                    Text(
                        status,
                        color = colors.onPrimaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(scale.sectionGap))

        // Layer 1 tray holding Layer 2 animated connected rows with wave entrance.
        ExpressiveWaveEntrance(index = 2, modifier = Modifier.fillMaxWidth()) {
            ExpressiveLayerTray(padding = scale.trayPadding) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(scale.groupItemGap)
                ) {
                    options.forEachIndexed { index, spec ->
                        val rowAlpha = if (spec.enabled) 1f else 0.54f
                        val iconBg = if (spec.highlighted) colors.primaryContainer else colors.surfaceContainerHighest
                        val iconTint = if (spec.highlighted) colors.onPrimaryContainer else colors.onSurface

                        ExpressiveWaveEntrance(index = 2 + index, modifier = Modifier.fillMaxWidth()) {
                            ExpressiveSegmentedRow(
                                index = index,
                                count = options.size,
                                onClick = spec.onClick,
                                enabled = spec.enabled,
                                highlighted = spec.highlighted,
                                role = Role.Button,
                                description = spec.description,
                                minHeight = scale.loginRowMinHeight,
                                contentPadding = PaddingValues(
                                    horizontal = if (scale.narrow) RockSpacing.sm else RockSpacing.md,
                                    vertical = if (scale.compactHeight) RockSpacing.xs else RockSpacing.sm
                                ),
                                modifier = if (spec.highlighted && spec.enabled) {
                                    Modifier.expressiveShimmerSweep(
                                        enabled = true,
                                        cornerRadiusDp = RockRadius.lg,
                                        tint = colors.primary,
                                        durationMillis = 4200,
                                        peakAlpha = 0.09f
                                    )
                                } else {
                                    Modifier
                                }
                            ) { trailingNudge ->
                                Surface(
                                    modifier = Modifier.size(scale.iconWellSize + if (scale.compactHeight) 2.dp else 4.dp),
                                    shape = RoundedCornerShape(
                                        if (scale.compactHeight) RockRadius.sm else RockRadius.md
                                    ),
                                    color = iconBg.copy(alpha = iconBg.alpha * rowAlpha)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            spec.icon.vector(selected = spec.highlighted),
                                            contentDescription = null,
                                            tint = iconTint.copy(alpha = rowAlpha),
                                            modifier = Modifier.size(if (scale.compactHeight) 18.dp else 21.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                                    ) {
                                        Text(
                                            spec.title,
                                            color = colors.onSurface.copy(alpha = rowAlpha),
                                            style = if (scale.narrow) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (spec.highlighted && spec.enabled && !scale.narrow) {
                                            ExpressivePulseDot(color = colors.primary, size = 5.dp)
                                        }
                                    }
                                    Text(
                                        spec.subtitle,
                                        color = colors.onSurfaceVariant.copy(alpha = rowAlpha),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .size(if (scale.compactHeight) 28.dp else 32.dp)
                                        .pressNudgeX(trailingNudge),
                                    shape = CircleShape,
                                    color = colors.surfaceContainerHighest.copy(alpha = if (spec.enabled) 0.78f else 0.35f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            RockIcon.ArrowForward.vector(),
                                            contentDescription = null,
                                            tint = (if (spec.highlighted) colors.primary else colors.onSurfaceVariant)
                                                .copy(alpha = rowAlpha),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!configured) {
            Spacer(Modifier.height(RockSpacing.xs))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RockRadius.md),
                color = colors.errorContainer.copy(alpha = 0.62f),
                border = expressiveLayerBorder(ExpressiveLayer.Item, error = true)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    Icon(
                        RockIcon.Info.vector(),
                        contentDescription = null,
                        tint = colors.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        tr("GitHub authorization is not configured in this build. Public repository access remains available."),
                        color = colors.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(scale.sectionGap))

        ExpressiveWaveEntrance(index = 5, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
            ) {
                ExpressiveActionButton(
                    onClick = onGuest,
                    variant = ExpressiveButtonVariant.Tonal,
                    minHeight = scale.secondaryButtonHeight,
                    description = "Continue with public repositories",
                    modifier = Modifier.fillMaxWidth()
                ) { iconNudge ->
                    Icon(
                        RockIcon.Public.vector(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(RockSpacing.xs))
                    Text(
                        tr("Continue without an account"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.pressNudgeX(iconNudge * 0.5f)
                    )
                }

                if (!scale.compactHeight) {
                    Text(
                        tr("GitHub Rock · secure developer access"),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TokenStage(
    loading: Boolean,
    scale: ExpressiveLayoutScale,
    onTokenLogin: (String) -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    onBack: () -> Unit,
    onGuest: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var token by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        ExpressiveWaveEntrance(index = 0, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
            ) {
                ExpressiveIconButton(
                    onClick = onBack,
                    description = "Back to login options"
                ) {
                    Icon(
                        RockIcon.Back.vector(),
                        contentDescription = null,
                        tint = colors.onSurface
                    )
                }
                Text(
                    tr("Application Login"),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(if (scale.veryCompact) RockSpacing.xs else scale.sectionGap))

        ExpressiveWaveEntrance(index = 1, modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(
                    tr("Personal access token"),
                    style = if (scale.veryCompact || scale.narrow) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
                if (!scale.veryCompact) {
                    Spacer(Modifier.height(RockSpacing.xxs))
                    Text(
                        tr("Paste a token created on GitHub to connect your account securely."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(if (scale.veryCompact) RockSpacing.sm else RockSpacing.lg))

        ExpressiveWaveEntrance(index = 2, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "GitHub personal access token" },
                label = { Text(tr("Token")) },
                placeholder = { Text("ghp_… / github_pat_…") },
                singleLine = true,
                shape = RoundedCornerShape(RockRadius.md),
                leadingIcon = {
                    Icon(
                        RockIcon.Lock.vector(),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    IconButton(onClick = { showToken = !showToken }) {
                        AnimatedContent(
                            targetState = showToken,
                            transitionSpec = {
                                (scaleIn(spring(dampingRatio = 0.6f, stiffness = 500f), initialScale = 0.6f) + fadeIn()) togetherWith
                                    (scaleOut(tween(100), targetScale = 0.6f) + fadeOut())
                            },
                            label = "toggleTokenVis"
                        ) { visible ->
                            Icon(
                                if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (visible) tr("Hide token") else tr("Show token"),
                                tint = colors.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = rockSurfaceColor(RockSurfaceRole.Interactive),
                    unfocusedContainerColor = rockSurfaceColor(RockSurfaceRole.Card),
                    focusedBorderColor = colors.primary,
                    unfocusedBorderColor = colors.outlineVariant
                ),
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                enabled = !loading
            )
        }

        if (!scale.veryCompact) {
            Spacer(Modifier.height(RockSpacing.sm))
            ExpressiveWaveEntrance(index = 3, modifier = Modifier.fillMaxWidth()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RockRadius.md),
                    color = rockSurfaceColor(RockSurfaceRole.Card),
                    border = expressiveLayerBorder(ExpressiveLayer.Item)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.sm),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                    ) {
                        Icon(
                            RockIcon.Security.vector(selected = true),
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            tr("The token is checked with GitHub and stored encrypted on this device. Never send it in chat. Classic scopes include dangerous delete/admin permissions — uncheck any you do not want on GitHub before creating it."),
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        ExpressiveWaveEntrance(index = 4, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ExpressiveActionButton(
                    onClick = { onTokenLogin(token); token = "" },
                    enabled = token.isNotBlank() && !loading,
                    loading = loading,
                    shimmer = token.isNotBlank() && !loading,
                    variant = ExpressiveButtonVariant.Primary,
                    minHeight = scale.primaryButtonHeight,
                    description = "Sign in with token",
                    modifier = Modifier.fillMaxWidth()
                ) { iconNudge ->
                    Text(
                        tr("Sign in with token"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(RockSpacing.xs))
                    Icon(
                        RockIcon.ArrowForward.vector(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(18.dp)
                            .pressNudgeX(iconNudge)
                    )
                }

                Spacer(Modifier.height(RockSpacing.xxs))

                ExpressiveTextAction(
                    text = tr("Create classic token on GitHub"),
                    onClick = { onOpenGitHubUrl(ClassicTokenCreation.url()) },
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold
                )
                if (!scale.veryCompact) {
                    ExpressiveTextAction(
                        text = tr("Continue without an account"),
                        onClick = onGuest,
                        description = "Continue with public repositories"
                    )
                }
            }
        }
    }
}

@Composable
private fun BrowserAuthorizationStage(
    authorizationUrl: String,
    status: String?,
    scale: ExpressiveLayoutScale,
    onOpen: (String) -> Unit,
    onRestart: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.75f))

        // Concentric expanding radar waves radiating from the waiting orb
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(if (scale.compactHeight) 144.dp else 196.dp)
                .expressiveRadarWaves(color = colors.primary, enabled = true)
        ) {
            Surface(
                modifier = Modifier.size(if (scale.compactHeight) 78.dp else 102.dp),
                shape = RoundedCornerShape(RockRadius.xl),
                color = rockSurfaceColor(RockSurfaceRole.Elevated),
                border = expressiveLayerBorder(ExpressiveLayer.Elevated, highlighted = true),
                shadowElevation = if (colors.background == Color.Black) RockElevation.flat else RockElevation.raised
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AppLoadingIndicator(compact = scale.compactHeight)
                }
            }
        }

        Spacer(Modifier.height(if (scale.compactHeight) RockSpacing.sm else RockSpacing.md))

        Text(
            tr("Waiting for GitHub"),
            color = colors.onBackground,
            style = if (scale.compactHeight) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )

        Spacer(Modifier.height(RockSpacing.xs))

        Text(
            status ?: "Approve GitHub Rock in your browser. Return to the app when authorization is complete.",
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            maxLines = if (scale.compactHeight) 2 else 4,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(RockSpacing.md))

        Surface(
            shape = RoundedCornerShape(RockRadius.pill),
            color = colors.primaryContainer.copy(alpha = 0.78f),
            border = expressiveLayerBorder(ExpressiveLayer.Elevated, highlighted = true)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = RockSpacing.md, vertical = RockSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                ExpressivePulseDot(color = colors.onPrimaryContainer, size = 6.dp)
                Text(
                    tr("Authorization is waiting for your GitHub approval."),
                    color = colors.onPrimaryContainer,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.weight(1f))

        ExpressiveActionButton(
            onClick = { onOpen(authorizationUrl) },
            variant = ExpressiveButtonVariant.Primary,
            minHeight = scale.primaryButtonHeight,
            description = "Open GitHub authorization page again",
            modifier = Modifier.fillMaxWidth()
        ) { iconNudge ->
            Icon(RockIcon.OpenInBrowser.vector(), contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(RockSpacing.xs))
            Text(
                tr("Open GitHub authorization"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Spacer(Modifier.width(RockSpacing.xxs))
            Icon(
                RockIcon.ArrowForward.vector(),
                contentDescription = null,
                modifier = Modifier
                    .size(16.dp)
                    .pressNudgeX(iconNudge)
            )
        }

        Spacer(Modifier.height(RockSpacing.xxs))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ExpressiveTextAction(text = tr("Start over"), onClick = onRestart)
            ExpressiveTextAction(text = tr("Cancel browser sign-in"), onClick = onCancel)
        }
    }
}

@Composable
private fun DeviceCodeStage(
    code: DeviceCodeResponse,
    loading: Boolean,
    status: String?,
    copied: Boolean,
    remainingSeconds: Long,
    scale: ExpressiveLayoutScale,
    onCopyCode: () -> Unit,
    onCheckAuthorization: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    onRestart: () -> Unit,
    onCancel: () -> Unit,
    onGuest: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalRockMotion.current
    val expired = remainingSeconds <= 0L
    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60
    val totalSeconds = code.expiresIn.coerceAtLeast(1)
    val timeFraction by animateFloatAsState(
        targetValue = (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "codeExpiryFraction"
    )
    val codeInk by animateColorAsState(
        targetValue = if (expired) colors.error else colors.primary,
        animationSpec = RockMotion.content(motion),
        label = "deviceCodeColor"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!scale.compactHeight) {
            Spacer(Modifier.weight(0.55f))
        }

        ExpressiveWaveEntrance(index = 0) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    tr("Authorize GitHub Rock"),
                    color = colors.onBackground,
                    style = if (scale.compactHeight || scale.narrow) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(RockSpacing.xxs))
                Text(
                    status ?: "Complete the one-time authorization in GitHub.",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    maxLines = if (scale.compactHeight) 2 else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(if (scale.compactHeight) RockSpacing.sm else RockSpacing.lg))

        // Layer 1 tray wrapping Layer 3 animated code showcase card
        ExpressiveWaveEntrance(index = 1, modifier = Modifier.fillMaxWidth()) {
            ExpressiveLayerTray(padding = scale.trayPadding) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressiveShimmerSweep(
                            enabled = !expired && colors.background != Color.Black,
                            cornerRadiusDp = RockRadius.lg,
                            tint = colors.primary,
                            durationMillis = 4200,
                            peakAlpha = 0.12f
                        ),
                    shape = RoundedCornerShape(RockRadius.lg),
                    color = rockSurfaceColor(RockSurfaceRole.Elevated),
                    border = expressiveLayerBorder(
                        layer = ExpressiveLayer.Elevated,
                        highlighted = !expired,
                        error = expired
                    ),
                    shadowElevation = if (colors.background == Color.Black) RockElevation.flat else RockElevation.raised
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (scale.narrow) RockSpacing.md else RockSpacing.lg,
                                vertical = if (scale.compactHeight) RockSpacing.md else RockSpacing.xl
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(
                            if (scale.compactHeight) RockSpacing.xs else RockSpacing.sm
                        )
                    ) {
                        Text(
                            tr("ONE-TIME CODE"),
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.6.sp
                        )
                        ExpressivePopIcon(key = code.userCode) {
                            Text(
                                code.userCode,
                                color = codeInk,
                                style = MaterialTheme.typography.displayLarge.tabular.copy(
                                    fontSize = if (scale.compactHeight || scale.narrow) 27.sp else 32.sp,
                                    lineHeight = if (scale.compactHeight || scale.narrow) 34.sp else 40.sp,
                                    letterSpacing = if (scale.narrow) 2.sp else 2.5.sp
                                ),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.semantics { contentDescription = "One-time code ${code.userCode}" }
                            )
                        }
                        // Smooth animated expiry track + label pill
                        Column(
                            modifier = Modifier.fillMaxWidth(0.78f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .background(colors.surfaceContainerHighest, RoundedCornerShape(RockRadius.pill))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(timeFraction)
                                        .fillMaxHeight()
                                        .background(codeInk, RoundedCornerShape(RockRadius.pill))
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs + 2.dp)
                            ) {
                                Icon(
                                    RockIcon.Timer.vector(),
                                    contentDescription = null,
                                    tint = if (expired) colors.error else colors.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    if (!expired) "Expires in %02d:%02d".format(minutes, seconds) else "Code expired",
                                    color = if (expired) colors.error else colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium.tabular,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        ExpressiveInlinePillButton(
                            text = if (copied) "Copied automatically" else "Copy code",
                            onClick = onCopyCode,
                            highlighted = copied,
                            description = "Copy GitHub verification code",
                            leadingIcon = {
                                ExpressivePopIcon(key = copied) {
                                    Icon(
                                        if (copied) RockIcon.Check.vector(selected = true) else RockIcon.Copy.vector(),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(RockSpacing.sm))

        Text(
            tr("Tap Open GitHub authorization. A small browser sheet opens when supported; this code stays here and is copied. Approve, close the sheet, and sign-in finishes automatically. If GitHub asks you to sign in, do it only on github.com."),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.weight(1f))

        ExpressiveWaveEntrance(index = 2, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                ExpressiveActionButton(
                    onClick = { onOpenGitHubUrl(code.directVerificationUri) },
                    enabled = !expired,
                    variant = ExpressiveButtonVariant.Primary,
                    minHeight = scale.primaryButtonHeight,
                    description = "Open GitHub authorization page",
                    modifier = Modifier.fillMaxWidth()
                ) { iconNudge ->
                    Icon(RockIcon.OpenInBrowser.vector(), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(RockSpacing.xs))
                    Text(
                        tr("Open GitHub authorization"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(RockSpacing.xxs))
                    Icon(
                        RockIcon.ArrowForward.vector(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(16.dp)
                            .pressNudgeX(iconNudge)
                    )
                }

                ExpressiveActionButton(
                    onClick = onCheckAuthorization,
                    enabled = !loading && !expired,
                    loading = loading,
                    variant = ExpressiveButtonVariant.Outlined,
                    minHeight = scale.secondaryButtonHeight,
                    description = "Check GitHub authorization",
                    modifier = Modifier.fillMaxWidth()
                ) { _ ->
                    if (!loading) {
                        Icon(RockIcon.Check.vector(), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(RockSpacing.xs))
                    }
                    Text(
                        if (loading) "Checking authorization…" else "I already authorized",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ExpressiveTextAction(text = tr("Cancel"), onClick = onCancel)
                    ExpressiveTextAction(text = tr("Start over"), onClick = onRestart)
                    ExpressiveTextAction(
                        text = tr("Continue without an account"),
                        onClick = onGuest
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorStage(
    message: String,
    scale: ExpressiveLayoutScale,
    onRetry: () -> Unit,
    onBackToOptions: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ambient = rememberExpressiveAmbientEnabled()
    val shakeX = remember { Animatable(0f) }
    LaunchedEffect(message, ambient) {
        if (!ambient) return@LaunchedEffect
        shakeX.snapTo(0f)
        for (target in listOf(-9f, 7f, -4f, 2f, 0f)) {
            shakeX.animateTo(target, tween(durationMillis = 55, easing = FastOutSlowInEasing))
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.75f))

        Surface(
            modifier = Modifier
                .size(if (scale.compactHeight) 60.dp else 78.dp)
                .graphicsLayer { translationX = shakeX.value.dp.toPx() },
            shape = RoundedCornerShape(RockRadius.lg),
            color = colors.errorContainer,
            border = expressiveLayerBorder(ExpressiveLayer.Elevated, error = true)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    RockIcon.Error.vector(selected = true),
                    contentDescription = null,
                    tint = colors.onErrorContainer,
                    modifier = Modifier.size(if (scale.compactHeight) 28.dp else 36.dp)
                )
            }
        }

        Spacer(Modifier.height(if (scale.compactHeight) RockSpacing.sm else RockSpacing.md))

        Text(
            tr("Authorization needs another try"),
            color = colors.onBackground,
            style = if (scale.compactHeight) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )

        Spacer(Modifier.height(RockSpacing.sm))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(RockRadius.lg),
            color = rockSurfaceColor(RockSurfaceRole.Card),
            border = expressiveLayerBorder(ExpressiveLayer.Item, error = true)
        ) {
            Text(
                message,
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(RockSpacing.md)
            )
        }

        Spacer(Modifier.weight(1f))

        ExpressiveActionButton(
            onClick = onRetry,
            variant = ExpressiveButtonVariant.Primary,
            minHeight = scale.primaryButtonHeight,
            description = "Retry GitHub authorization",
            modifier = Modifier.fillMaxWidth()
        ) { iconNudge ->
            Text(
                tr("Try again"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(RockSpacing.xs))
            Icon(
                RockIcon.ArrowForward.vector(),
                contentDescription = null,
                modifier = Modifier
                    .size(18.dp)
                    .pressNudgeX(iconNudge)
            )
        }

        Spacer(Modifier.height(RockSpacing.xs))

        ExpressiveActionButton(
            onClick = onBackToOptions,
            variant = ExpressiveButtonVariant.Outlined,
            minHeight = scale.secondaryButtonHeight,
            description = "Back to login options",
            modifier = Modifier.fillMaxWidth()
        ) { _ ->
            Text(
                tr("Back to login options"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
