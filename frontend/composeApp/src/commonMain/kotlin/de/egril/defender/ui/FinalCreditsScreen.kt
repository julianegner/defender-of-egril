package de.egril.defender.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperether.resources.stringResource
import defender_of_egril.composeapp.generated.resources.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val CREDITS_BACKGROUND_COLOR = Color(0xFF1A1A1A)
private val CREDITS_TITLE_COLOR = Color(0xFFFFD700)
private val CREDITS_SECTION_COLOR = Color(0xFFFFA500)
private val CREDITS_TEXT_COLOR = Color(0xFFE0E0E0)
private val CREDITS_SUB_TEXT_COLOR = Color(0xFFAAAAAA)

private const val SCROLL_DURATION_MS = 60_000

/** Delay in milliseconds before auto-transitioning from the victory screen to credits. */
const val FINAL_CREDITS_TRANSITION_DELAY_MS = 5_000L

// ── Background image animation constants ─────────────────────────────────────

/** How long each image fades in (ms). */
private const val IMAGE_FADE_IN_MS = 1_200

/** How long each image stays fully visible (ms). 1.6× the original 5 000 ms. */
private const val IMAGE_HOLD_MS = 8_000

/** How long each image fades out (ms). */
private const val IMAGE_FADE_OUT_MS = 1_200

/** Total lifetime of one image (ms). */
private const val IMAGE_TOTAL_MS = (IMAGE_FADE_IN_MS + IMAGE_HOLD_MS + IMAGE_FADE_OUT_MS).toLong()

/** How often a new image slot is started (ms). Keeps 1-3 images visible simultaneously. */
private const val IMAGE_SPAWN_INTERVAL_MS = 2_500L

/** Maximum number of images visible at the same time. */
private const val MAX_SIMULTANEOUS_IMAGES = 3

/**
 * Pre-defined display slots: (widthFraction, offsetXFraction, offsetYFraction).
 * widthFraction   – image width as fraction of screen width (0–1).
 * offsetXFraction – left edge as fraction of screen width.
 * offsetYFraction – top edge as fraction of screen height.
 * The sequence is cycled deterministically (no randomness).
 *
 * The screen is divided into four non-overlapping quadrants:
 *   A = upper-left  (x ≤ 0.48, y ≤ 0.48)
 *   B = lower-right (x ≥ 0.52, y ≥ 0.52)
 *   C = upper-right (x ≥ 0.52, y ≤ 0.48)
 *   D = lower-left  (x ≤ 0.48, y ≥ 0.52)
 *
 * Slots follow the pattern A,B,C,D,A,B,C,D so every group of three
 * simultaneously visible images occupies three different quadrants,
 * guaranteeing zero pixel overlap.
 */
private data class ImageSlot(
    val widthFraction: Float,
    val offsetXFraction: Float,
    val offsetYFraction: Float,
)

private val IMAGE_SLOTS =
    listOf(
        ImageSlot(0.42f, 0.03f, 0.05f), // A – upper-left,  large
        ImageSlot(0.40f, 0.56f, 0.56f), // B – lower-right, large
        ImageSlot(0.34f, 0.62f, 0.06f), // C – upper-right, medium
        ImageSlot(0.36f, 0.04f, 0.58f), // D – lower-left,  medium
        ImageSlot(0.28f, 0.06f, 0.08f), // A – upper-left,  small
        ImageSlot(0.30f, 0.64f, 0.62f), // B – lower-right, small
        ImageSlot(0.38f, 0.58f, 0.05f), // C – upper-right, large
        ImageSlot(0.40f, 0.03f, 0.54f), // D – lower-left,  large
    )

/**
 * Maps a drawable resource name (without extension) to a [DrawableResource].
 * Returns null for unknown names.
 */
private fun drawableResourceByName(name: String): DrawableResource? =
    when (name) {
        "world_map_background" -> Res.drawable.world_map_background
        "dragon_destroying_mine" -> Res.drawable.dragon_destroying_mine
        "ewhad_message_background" -> Res.drawable.message_background_ewhad
        "story_message_background" -> Res.drawable.message_background_story
        "location_fortress" -> Res.drawable.location_fortress
        "location_round_tower" -> Res.drawable.location_round_tower
        "location_square_tower" -> Res.drawable.location_square_tower
        "location_forest" -> Res.drawable.location_forest
        "location_village" -> Res.drawable.location_village
        "location_city" -> Res.drawable.location_city
        "location_prison" -> Res.drawable.location_prison
        "location_prison2" -> Res.drawable.location_prison2
        "location_dance" -> Res.drawable.location_dance
        "location_cross" -> Res.drawable.location_cross
        "location_scroll" -> Res.drawable.location_scroll
        "location_creek" -> Res.drawable.location_creek
        "location_creek_valley" -> Res.drawable.location_creek_valley
        "location_maelstrom" -> Res.drawable.location_maelstrom
        "location_river" -> Res.drawable.location_river
        "location_spiral" -> Res.drawable.location_spiral
        "location_woods" -> Res.drawable.location_woods
        "location_start" -> Res.drawable.location_start
        "gate" -> Res.drawable.gate
        "barricade" -> Res.drawable.barricade
        "trap" -> Res.drawable.trap
        "bomb" -> Res.drawable.bomb
        "dig_outcome_gold" -> Res.drawable.dig_outcome_gold
        "dig_outcome_diamond" -> Res.drawable.dig_outcome_diamond
        "dig_outcome_gem_blue" -> Res.drawable.dig_outcome_gem_blue
        "dig_outcome_gem_green" -> Res.drawable.dig_outcome_gem_green
        "dig_outcome_gem_red" -> Res.drawable.dig_outcome_gem_red
        "dig_outcome_brass" -> Res.drawable.dig_outcome_brass
        "dig_outcome_silver" -> Res.drawable.dig_outcome_silver
        "dig_outcome_dragon" -> Res.drawable.dig_outcome_dragon
        "dig_outcome_rubble" -> Res.drawable.dig_outcome_rubble
        else -> null
    }

/** An active background image being animated. */
private class AnimatedBackgroundImage(
    val resource: DrawableResource,
    val slot: ImageSlot,
    val id: Int,
) {
    val alpha = Animatable(0f)
}

/**
 * Final credits screen shown after winning "The Final Stand" (the last level).
 *
 * Two-layer display:
 * - Lower layer: game images that fade in one at a time at different sizes and positions,
 *   with 1–3 images visible simultaneously.
 * - Upper layer: scrolling credits text (developers, sound effects, background music).
 *
 * The display is fully deterministic – images and text always appear in the same order.
 * Clicking/tapping anywhere dismisses the credits and returns to the world map.
 *
 * @param animationsEnabled When false, all continuous animations (background image cycle and
 *   auto-scroll) are disabled. Use this in tests to prevent infinite animation loops from
 *   blocking [androidx.compose.ui.test.ComposeTestRule.setContent] via its internal idle-wait.
 */
@Composable
fun FinalCreditsScreen(
    onDismiss: () -> Unit,
    animationsEnabled: Boolean = true,
) {
    val scrollState = rememberScrollState()
    val focusRequester = remember { FocusRequester() }

    // Start background music when entering final credits
    LaunchedEffect(Unit) {
        de.egril.defender.audio.GlobalBackgroundMusicManager.playMusic(
            de.egril.defender.audio.BackgroundMusic.FINAL_CREDITS,
            loop = true,
        )
    }

    // Stop background music when leaving final credits
    DisposableEffect(Unit) {
        onDispose {
            de.egril.defender.audio.GlobalBackgroundMusicManager
                .stopMusic()
        }
    }

    // Start auto-scrolling when the screen appears (skipped in tests)
    if (animationsEnabled) {
        LaunchedEffect(Unit) {
            delay(500)
            scrollState.animateScrollTo(
                value = scrollState.maxValue,
                animationSpec = tween(durationMillis = SCROLL_DURATION_MS, easing = LinearEasing),
            )
        }
    }

    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: IllegalStateException) {
            // The node may not yet be attached when first composed; keyboard dismissal
            // still works once focus settles and pointer dismissal always remains available.
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(CREDITS_BACKGROUND_COLOR)
                .focusRequester(focusRequester)
                .focusTarget()
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        when (event.key) {
                            Key.Enter, Key.NumPadEnter, Key.Escape, Key.Back -> {
                                onDismiss()
                                true
                            }
                            else -> false
                        }
                    } else {
                        false
                    }
                }.clickable { onDismiss() },
    ) {
        // ── Lower layer: animated background images ───────────────────────────
        if (animationsEnabled) {
            CreditsAnimatedBackground()
        }

        // ── Upper layer: scrolling credits text ───────────────────────────────
        // Bottom padding reserves space for the "Click anywhere" hint so credits
        // text never scrolls behind it.
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(bottom = 48.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(end = 12.dp)
                        .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(600.dp))
                CreditsTitle()
                Spacer(modifier = Modifier.height(48.dp))
                CreditsDeveloperSection()
                Spacer(modifier = Modifier.height(48.dp))
                CreditsContributorsSection()
                Spacer(modifier = Modifier.height(48.dp))
                CreditsSoundEffectsSection()
                Spacer(modifier = Modifier.height(48.dp))
                CreditsBackgroundMusicSection()
                Spacer(modifier = Modifier.height(48.dp))
                CreditsSoftwareSection()
                Spacer(modifier = Modifier.height(48.dp))
                CreditsSpecialThanksSection()
                Spacer(modifier = Modifier.height(64.dp))
                CreditsThankYou()
                Spacer(modifier = Modifier.height(600.dp))
            }
            SharedVerticalScrollbar(rememberScrollbarAdapter(scrollState))
        }

        // Hint at the bottom
        Text(
            text = stringResource(Res.string.credits_click_to_skip),
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
                    .alpha(0.5f),
            color = CREDITS_TEXT_COLOR,
            fontSize = 12.sp,
        )
    }
}

/**
 * Lower layer: images fade in one by one at varying sizes and positions,
 * with 1–[MAX_SIMULTANEOUS_IMAGES] images visible at a time.
 * The sequence is deterministic (no randomness).
 */
@Composable
private fun CreditsAnimatedBackground() {
    val imageResources =
        remember {
            FinalCreditsData.backgroundImageNames.mapNotNull { drawableResourceByName(it) }
        }
    val activeImages = remember { mutableStateListOf<AnimatedBackgroundImage>() }
    val scope = rememberCoroutineScope()

    // Spawn images in a fixed order on a fixed schedule
    LaunchedEffect(imageResources) {
        var imageIndex = 0
        var slotIndex = 0
        var nextId = 0

        while (true) {
            if (activeImages.size < MAX_SIMULTANEOUS_IMAGES && imageResources.isNotEmpty()) {
                val resource = imageResources[imageIndex % imageResources.size]
                val slot = IMAGE_SLOTS[slotIndex % IMAGE_SLOTS.size]
                val display = AnimatedBackgroundImage(resource, slot, nextId++)

                activeImages.add(display)
                imageIndex++
                slotIndex++

                // Animate this image independently
                scope.launch {
                    display.alpha.animateTo(
                        0.25f,
                        animationSpec = tween(IMAGE_FADE_IN_MS, easing = LinearEasing),
                    )
                    delay(IMAGE_HOLD_MS.toLong())
                    display.alpha.animateTo(
                        0f,
                        animationSpec = tween(IMAGE_FADE_OUT_MS, easing = LinearEasing),
                    )
                    activeImages.remove(display)
                }
            }
            delay(IMAGE_SPAWN_INTERVAL_MS)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight

        activeImages.forEach { img ->
            val imageWidth = screenWidth * img.slot.widthFraction
            val offsetX = screenWidth * img.slot.offsetXFraction
            val offsetY = screenHeight * img.slot.offsetYFraction
            // Cap height to 44% of screen height so images stay within their quadrant
            val maxImageHeight = screenHeight * 0.44f

            Image(
                painter = painterResource(img.resource),
                contentDescription = null,
                modifier =
                    Modifier
                        .offset(x = offsetX, y = offsetY)
                        .width(imageWidth)
                        .heightIn(max = maxImageHeight)
                        .alpha(img.alpha.value),
                contentScale = ContentScale.FillWidth,
            )
        }
    }
}

@Composable
private fun CreditsTitle() {
    Text(
        text = stringResource(Res.string.credits_game_title),
        color = CREDITS_TITLE_COLOR,
        fontSize = 40.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(Res.string.credits_title),
        color = CREDITS_SUB_TEXT_COLOR,
        fontSize = 18.sp,
        fontStyle = FontStyle.Italic,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun CreditsSectionHeader(title: String) {
    Spacer(modifier = Modifier.height(8.dp))
    HorizontalDivider(
        color = CREDITS_SECTION_COLOR.copy(alpha = 0.4f),
        thickness = 1.dp,
        modifier = Modifier.fillMaxWidth(0.6f),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = title,
        color = CREDITS_SECTION_COLOR,
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    HorizontalDivider(
        color = CREDITS_SECTION_COLOR.copy(alpha = 0.4f),
        thickness = 1.dp,
        modifier = Modifier.fillMaxWidth(0.6f),
    )
    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
private fun CreditsDeveloperSection() {
    CreditsSectionHeader(title = stringResource(Res.string.credits_section_developers))
    FinalCreditsData.developers.forEach { name ->
        Text(
            text = name,
            color = CREDITS_TEXT_COLOR,
            fontSize = 18.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun CreditsSoundEffectsSection() {
    CreditsSectionHeader(title = stringResource(Res.string.credits_section_sound_effects))
    FinalCreditsData.soundEffectsCredits.forEach { entry ->
        Text(
            text = entry.author,
            color = CREDITS_TEXT_COLOR,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = entry.description,
            color = CREDITS_SUB_TEXT_COLOR,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun CreditsBackgroundMusicSection() {
    CreditsSectionHeader(title = stringResource(Res.string.credits_section_background_music))
    FinalCreditsData.backgroundMusicCredits.forEach { entry ->
        Text(
            text = entry.author,
            color = CREDITS_TEXT_COLOR,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = entry.description,
            color = CREDITS_SUB_TEXT_COLOR,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun CreditsContributorsSection() {
    CreditsSectionHeader(title = stringResource(Res.string.credits_section_contributors))
    FinalCreditsData.contributors.forEach { entry ->
        Text(
            text = "${entry.name} – ${entry.contribution}",
            color = CREDITS_TEXT_COLOR,
            fontSize = 18.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun CreditsSoftwareSection() {
    CreditsSectionHeader(title = stringResource(Res.string.credits_section_software_used))
    FinalCreditsData.softwareCredits.forEach { entry ->
        Text(
            text = entry.name,
            color = CREDITS_TEXT_COLOR,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = entry.description,
            color = CREDITS_SUB_TEXT_COLOR,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun CreditsSpecialThanksSection() {
    CreditsSectionHeader(title = stringResource(Res.string.credits_section_special_thanks))
    FinalCreditsData.specialThanks.forEach { entry ->
        Text(
            text = entry.name,
            color = CREDITS_TEXT_COLOR,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = entry.reason,
            color = CREDITS_SUB_TEXT_COLOR,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun CreditsThankYou() {
    Text(
        text = stringResource(Res.string.credits_thank_you),
        color = CREDITS_TITLE_COLOR,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}
