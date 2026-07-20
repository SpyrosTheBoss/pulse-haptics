package com.pulse.haptics.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.pulse.haptics.ui.theme.RadiusFullPercent
import kotlinx.coroutines.launch

/**
 * One onboarding page. [beatIntervalMs] is the orb's pulse period: page 1 breathes
 * ambiently, page 2 runs at a musical tempo (and is the page that fires real haptics),
 * page 3 settles into a steady, confident beat.
 */
private data class OnboardingPage(
    val eyebrow: String,
    val headline: String,
    val body: String,
    val beatIntervalMs: Int,
)

private val pages = listOf(
    OnboardingPage(
        eyebrow = "01 · YOUR MUSIC",
        headline = "Music you can hold.",
        body = "Pulse plays the songs already on your phone — no account, no cloud, " +
            "nothing between you and the track.",
        beatIntervalMs = 2200,
    ),
    OnboardingPage(
        eyebrow = "02 · THE PULSE",
        headline = "Your phone beats with the bass.",
        body = "Pulse listens to each song and locks precise haptics to its rhythm — " +
            "you don't just hear the beat, you hold it.",
        beatIntervalMs = 545, // ~110 BPM: fast enough to read as music, not as a buzz.
    ),
    OnboardingPage(
        eyebrow = "03 · READY",
        headline = "Every song, felt.",
        body = "Point Pulse at your music folder and it does the rest. Tune the strength " +
            "any time from Controls.",
        beatIntervalMs = 750, // 80 BPM — an unhurried, settled heartbeat.
    ),
)

/** The page whose orb drives real haptic ticks (see [OnboardingScreen]'s `onPulse`). */
private const val HapticDemoPage = 1

private const val OrbSizeDp = 190

/**
 * Multi-page first-run welcome carousel. Still presentational as far as permissions and
 * folder selection go — those live in [com.pulse.haptics.MainActivity] and the library
 * screen, and this screen hands off via [onGetStarted] from the final page.
 *
 * [onPulse] is invoked once per orb pulse while the haptic demo page (page 2) is the
 * settled page, so the user *feels* the pitch while reading it. It defaults to a no-op:
 * pass a real vibrator call from the host to make the demo audible-in-the-hand.
 */
@Composable
fun OnboardingScreen(onGetStarted: () -> Unit, onPulse: () -> Unit = {}) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme
    val emberGlow = colorScheme.primary.copy(alpha = 0.22f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .drawBehind {
                // Faint ember bloom behind the orb — the screen's only second "color".
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(emberGlow, Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.38f),
                        radius = size.maxDimension * 0.6f,
                    ),
                )
            },
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onGetStarted) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.onBackground.copy(alpha = 0.5f),
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { page ->
                OnboardingPageContent(
                    page = pages[page],
                    // Only the settled haptic page ticks: an orb scrolling past off-screen
                    // must stay silent.
                    onPulse = if (page == HapticDemoPage) onPulse else null,
                    isSettled = pagerState.settledPage == page,
                )
            }

            PageIndicator(
                pageCount = pages.size,
                currentPage = pagerState.currentPage,
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            )

            val isLastPage = pagerState.currentPage == pages.lastIndex
            Button(
                onClick = {
                    if (isLastPage) {
                        onGetStarted()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .height(56.dp)
                    .shadow(
                        elevation = 18.dp,
                        shape = RoundedCornerShape(percent = RadiusFullPercent),
                        ambientColor = colorScheme.primary,
                        spotColor = colorScheme.primary,
                    ),
                shape = RoundedCornerShape(percent = RadiusFullPercent),
                colors = ButtonDefaults.buttonColors(
                    // Cream pill, not ember: `primary` stays reserved for haptic meaning.
                    containerColor = colorScheme.onBackground,
                    contentColor = colorScheme.background,
                ),
            ) {
                Text(
                    text = if (isLastPage) "Get started" else "Continue",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
private fun OnboardingPageContent(
    page: OnboardingPage,
    onPulse: (() -> Unit)?,
    isSettled: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        PulsingOrb(
            beatIntervalMs = page.beatIntervalMs,
            onPulse = onPulse,
            pulsesEnabled = isSettled,
        )

        Spacer(modifier = Modifier.height(36.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = page.eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = page.headline,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = page.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
            )
        }
    }
}

/**
 * The hero: an ember orb that beats once every [beatIntervalMs], throwing two expanding
 * rings on each beat. When [onPulse] is non-null and [pulsesEnabled] is true, every beat
 * also fires a real haptic tick — visual and tactile driven by the *same* loop, per the
 * design system's "what you see is what you feel" rule.
 */
@Composable
private fun PulsingOrb(
    beatIntervalMs: Int,
    onPulse: (() -> Unit)?,
    pulsesEnabled: Boolean,
) {
    val phase = remember { Animatable(0f) }
    val currentOnPulse by rememberUpdatedState(onPulse)
    val hapticsOn by rememberUpdatedState(pulsesEnabled && onPulse != null)

    LaunchedEffect(beatIntervalMs) {
        while (true) {
            if (hapticsOn) currentOnPulse?.invoke()
            phase.snapTo(0f)
            phase.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = beatIntervalMs, easing = LinearEasing),
            )
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val orbBrushColors = remember(colorScheme.primary, colorScheme.secondary) {
        listOf(colorScheme.primary, colorScheme.secondary)
    }

    Box(
        modifier = Modifier.size((OrbSizeDp * 1.7f).dp),
        contentAlignment = Alignment.Center,
    ) {
        OrbCanvas(
            phase = phase.asState(),
            orbColors = orbBrushColors,
            ringColor = colorScheme.primary,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun OrbCanvas(
    phase: State<Float>,
    orbColors: List<Color>,
    ringColor: Color,
    modifier: Modifier = Modifier,
) {
    val p by phase
    Canvas(modifier = modifier) {
        val orbRadius = (OrbSizeDp.dp.toPx() / 2f) * (1f + 0.045f * beatEnvelope(p))

        // Soft glow — a "shadow" made of light, so it survives on every API level.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ringColor.copy(alpha = 0.45f), Color.Transparent),
                center = center,
                radius = orbRadius * 1.75f,
            ),
            radius = orbRadius * 1.75f,
            center = center,
        )

        // Two rings expanding outward from the orb's edge on each beat, the second
        // half a beat behind so the surface never looks empty between hits.
        drawExpandingRing(ringColor, 0.40f, orbRadius, p, center)
        drawExpandingRing(ringColor, 0.25f, orbRadius, (p + 0.5f) % 1f, center)

        drawCircle(
            brush = Brush.radialGradient(
                colors = orbColors,
                center = Offset(center.x - orbRadius * 0.2f, center.y - orbRadius * 0.25f),
                radius = orbRadius * 1.15f,
            ),
            radius = orbRadius,
            center = center,
        )

        // Grain: the same static 1px scanline treatment the cover art uses.
        val orbPath = Path().apply {
            addOval(
                Rect(center = center, radius = orbRadius),
            )
        }
        clipPath(orbPath) {
            val grain = Color.Black.copy(alpha = 0.10f)
            var y = center.y - orbRadius
            while (y < center.y + orbRadius) {
                drawRect(
                    color = grain,
                    topLeft = Offset(center.x - orbRadius, y),
                    size = Size(orbRadius * 2f, 1f),
                )
                y += 3f
            }
        }
    }
}

private fun DrawScope.drawExpandingRing(
    color: Color,
    baseAlpha: Float,
    orbRadius: Float,
    progress: Float,
    center: Offset,
) {
    val radius = orbRadius * (1.06f + 0.55f * progress)
    drawCircle(
        color = color.copy(alpha = baseAlpha * (1f - progress)),
        radius = radius,
        center = center,
        style = Stroke(width = 1f),
    )
}

/**
 * Beat envelope: a fast attack then a longer decay, so the orb *hits* on the beat rather
 * than sliding smoothly between two sizes. Returns 0..1.
 */
private fun beatEnvelope(progress: Float): Float {
    val attack = 0.12f
    return if (progress < attack) {
        progress / attack
    } else {
        val decay = (progress - attack) / (1f - attack)
        (1f - decay) * (1f - decay)
    }
}

@Composable
private fun PageIndicator(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { index ->
            val isActive = index == currentPage
            val width by animateDpAsState(
                targetValue = if (isActive) 20.dp else 6.dp,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
                label = "dotWidth",
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .height(6.dp)
                    .width(width)
                    .background(
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f)
                        },
                        shape = RoundedCornerShape(percent = RadiusFullPercent),
                    ),
            )
        }
    }
}
