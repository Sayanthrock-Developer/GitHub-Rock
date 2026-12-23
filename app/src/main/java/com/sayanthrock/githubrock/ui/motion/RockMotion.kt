package com.sayanthrock.githubrock.ui.motion

import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.sayanthrock.githubrock.data.settings.AnimationStyle

/**
 * Resolved motion preferences for the current composition.
 *
 * Screens should read this through [LocalRockMotion] instead of threading
 * `reduceMotion` and `AnimationStyle` through every function signature.
 */
data class RockMotionConfig(
    val reduceMotion: Boolean = false,
    val style: AnimationStyle = AnimationStyle.Spring,
    val lowPerformance: Boolean = false,
    val speed: Float = 1f,
) {
    val enabled: Boolean get() = !reduceMotion
    val animateReveals: Boolean get() = enabled && !lowPerformance
    val animatePress: Boolean get() = enabled && !lowPerformance

    /** Style-aware duration. Reduced motion always collapses to 0 ms. */
    fun duration(baseMillis: Int): Int = when {
        reduceMotion -> 0
        lowPerformance -> minOf((baseMillis / speed.coerceIn(0.5f, 1.5f)).toInt(), 110)
        else -> {
            val styleAdjusted = when (style) {
                AnimationStyle.RockFlow -> baseMillis * 0.85f
                AnimationStyle.Cinematic -> baseMillis * 1.15f
                AnimationStyle.Liquid -> baseMillis * 0.9f
                AnimationStyle.Magnetic -> baseMillis * 0.8f
                else -> baseMillis.toFloat()
            }
            (styleAdjusted / speed.coerceIn(0.5f, 1.5f)).toInt().coerceAtLeast(0)
        }
    }

    /** Small capped stagger so long lists stay responsive. */
    fun stagger(index: Int): Int =
        if (!animateReveals) 0 else (index.coerceIn(0, 4) * 10)
}

val LocalRockMotion = staticCompositionLocalOf { RockMotionConfig() }

/**
 * Device-level motion constraints. Read once per activity so cold starts do not
 * repeatedly touch system services while composition is running.
 */
data class MotionCapabilities(
    /** Low-RAM device or battery saver: keep motion short and skip layered reveals. */
    val lowPerformance: Boolean = false,
    /** The user disabled system animations (animator + transition scale are 0). */
    val animationsDisabled: Boolean = false,
)

fun detectMotionCapabilities(context: Context): MotionCapabilities {
    val resolver = context.contentResolver
    fun scale(key: String): Float = runCatching {
        Settings.Global.getFloat(resolver, key, 1f)
    }.getOrDefault(1f)

    val animatorScale = scale(Settings.Global.ANIMATOR_DURATION_SCALE)
    val transitionScale = scale(Settings.Global.TRANSITION_ANIMATION_SCALE)
    val windowScale = scale(Settings.Global.WINDOW_ANIMATION_SCALE)
    val lowRam = runCatching {
        context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
    }.getOrDefault(false)
    val powerSave = runCatching {
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    }.getOrDefault(false)

    return MotionCapabilities(
        lowPerformance = lowRam || powerSave,
        animationsDisabled = animatorScale == 0f && transitionScale == 0f && windowScale == 0f,
    )
}

/** Resolves motion tokens against the user preference and the current device. */
@Composable
fun rememberRockMotionConfig(reduceMotion: Boolean, style: AnimationStyle, speed: Float = 1f): RockMotionConfig {
    val context = LocalContext.current
    val capabilities = remember(context) { detectMotionCapabilities(context) }
    return remember(reduceMotion, style, speed, capabilities) {
        RockMotionConfig(
            reduceMotion = reduceMotion || capabilities.animationsDisabled,
            style = style,
            lowPerformance = capabilities.lowPerformance,
            speed = speed.coerceIn(0.5f, 1.5f),
        )
    }
}

@Composable
fun ProvideRockMotion(config: RockMotionConfig, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRockMotion provides config, content = content)
}

/** Central motion tokens for GitHub Rock. Keep launches and transitions fast and interruptible. */
object RockMotion {
    const val Fast = 75
    const val Quick = 100
    const val Standard = 130
    const val Smooth = 175

    const val ScreenOpen = 110
    const val ScreenClose = 85
    const val DialogOpen = 110
    const val DialogClose = 80
    const val SheetOpen = 130
    const val SheetClose = 105
    const val Menu = 95
    const val Navigation = 115
    const val Press = 75

    fun <T> open(durationMillis: Int = Standard): AnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = FastOutSlowInEasing)

    fun <T> close(durationMillis: Int = Quick): AnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = FastOutLinearInEasing)

    fun <T> settle(durationMillis: Int = Smooth): AnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = LinearOutSlowInEasing)

    fun <T> fastOrZero(reduceMotion: Boolean, durationMillis: Int = Fast): AnimationSpec<T> =
        if (reduceMotion) tween(durationMillis = 0) else tween(durationMillis = durationMillis, easing = FastOutSlowInEasing)

    fun duration(reduceMotion: Boolean, durationMillis: Int): Int =
        if (reduceMotion) 0 else durationMillis

    /** Standard enter spec resolved from the current motion preferences. */
    fun <T> enter(config: RockMotionConfig, baseMillis: Int = Standard): AnimationSpec<T> =
        tween(durationMillis = config.duration(baseMillis), easing = FastOutSlowInEasing)

    /** Standard exit spec. Exits are intentionally shorter than entrances. */
    fun <T> exit(config: RockMotionConfig, baseMillis: Int = Quick): AnimationSpec<T> =
        tween(durationMillis = config.duration(baseMillis), easing = FastOutLinearInEasing)

    /** Content change spec used for size, scale and color transitions. */
    fun <T> content(config: RockMotionConfig): AnimationSpec<T> =
        if (!config.enabled || config.style == AnimationStyle.RockFlow || config.style == AnimationStyle.Cinematic) {
            tween(durationMillis = config.duration(Standard), easing = FastOutSlowInEasing)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = when (config.style) {
                    AnimationStyle.Liquid -> 320f
                    AnimationStyle.Magnetic -> 620f
                    else -> 460f
                },
            )
        }

    /** Press feedback is snappy and low-amplitude so it never feels floaty. */
    fun <T> press(config: RockMotionConfig): AnimationSpec<T> = pressIn(config)

    /**
     * Finger-down: very stiff, no bounce, so the scale/alpha/highlight lands
     * in the same frame the touch is seen. Obvious feedback, zero floatiness.
     */
    fun <T> pressIn(config: RockMotionConfig): AnimationSpec<T> =
        if (!config.enabled) {
            tween(durationMillis = 0)
        } else {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1150f)
        }

    /**
     * Finger-up: a touch of overshoot past rest (scale briefly above 1) so a
     * tap visibly "pops" back instead of silently returning. Amplitude stays
     * tiny because the press depth itself is only a few percent.
     */
    fun <T> pressOut(config: RockMotionConfig): AnimationSpec<T> =
        if (!config.enabled) {
            tween(durationMillis = 0)
        } else {
            spring(dampingRatio = 0.62f, stiffness = 460f)
        }

    /** Card/row entrance: quick spring settle with a barely-there overshoot. */
    fun <T> reveal(config: RockMotionConfig): AnimationSpec<T> =
        if (!config.enabled || config.lowPerformance) {
            tween(durationMillis = 0)
        } else {
            spring(dampingRatio = 0.86f, stiffness = 390f)
        }

    /** Expressive spatial spring with subtle tactile bounce for M3 Expressive transitions. */
    fun <T> expressiveSpring(config: RockMotionConfig): AnimationSpec<T> =
        if (!config.enabled || config.style == AnimationStyle.RockFlow) {
            tween(durationMillis = config.duration(Standard), easing = FastOutSlowInEasing)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = when (config.style) {
                    AnimationStyle.Liquid -> 310f
                    AnimationStyle.Magnetic -> 540f
                    else -> 400f
                },
            )
        }

    /** Shared navigation spec so the chrome and screen transitions feel related. */
    fun <T> navigation(config: RockMotionConfig): AnimationSpec<T> =
        tween(durationMillis = config.duration(Navigation), easing = FastOutSlowInEasing)

    // -- Screen enter/exit ---------------------------------------------------
    // Short, interruptible and direction-aware: forward pushes slide in from
    // the trailing edge with a small scale-up, pops mirror it. Only alpha,
    // translation and scale animate (render-layer properties), so a screen
    // change never triggers layout work. Reduced motion collapses every
    // duration to 0 ms, i.e. an instant cut with no movement at all.

    /** Forward navigation: the incoming screen. */
    fun screenEnter(config: RockMotionConfig): EnterTransition {
        val open = config.duration(ScreenOpen)
        return fadeIn(tween(open, easing = FastOutSlowInEasing)) +
            slideInHorizontally(tween(open, easing = FastOutSlowInEasing)) { it / 7 } +
            scaleIn(tween(open, easing = FastOutSlowInEasing), initialScale = 0.985f)
    }

    /** Forward navigation: the outgoing screen, faster than the entrance. */
    fun screenExit(config: RockMotionConfig): ExitTransition {
        val close = config.duration(ScreenClose)
        return fadeOut(tween(close, easing = FastOutLinearInEasing)) +
            slideOutHorizontally(tween(close, easing = FastOutLinearInEasing)) { -it / 10 } +
            scaleOut(tween(close, easing = FastOutLinearInEasing), targetScale = 0.99f)
    }

    /** Back/pop navigation: the screen being returned to. */
    fun screenPopEnter(config: RockMotionConfig): EnterTransition {
        val open = config.duration(ScreenOpen)
        return fadeIn(tween(open, easing = FastOutSlowInEasing)) +
            slideInHorizontally(tween(open, easing = FastOutSlowInEasing)) { -it / 10 } +
            scaleIn(tween(open, easing = FastOutSlowInEasing), initialScale = 0.99f)
    }

    /** Back/pop navigation: the screen being dismissed. */
    fun screenPopExit(config: RockMotionConfig): ExitTransition {
        val close = config.duration(ScreenClose)
        return fadeOut(tween(close, easing = FastOutLinearInEasing)) +
            slideOutHorizontally(tween(close, easing = FastOutLinearInEasing)) { it / 7 } +
            scaleOut(tween(close, easing = FastOutLinearInEasing), targetScale = 0.985f)
    }

    /** Same-level swap (tabs, segmented content): fade-through, no travel. */
    fun fadeThroughEnter(config: RockMotionConfig): EnterTransition =
        fadeIn(tween(config.duration(Fast), easing = FastOutSlowInEasing)) +
            scaleIn(tween(config.duration(Fast), easing = FastOutSlowInEasing), initialScale = 0.99f)

    fun fadeThroughExit(config: RockMotionConfig): ExitTransition =
        fadeOut(tween(config.duration(Fast), easing = FastOutLinearInEasing))
}
