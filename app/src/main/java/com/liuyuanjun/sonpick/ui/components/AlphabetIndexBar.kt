package com.liuyuanjun.sonpick.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.ChinesePinyinIndex
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Precision A–Z / # right-side quick index bar calibrated for short landscape car viewports
 * (e.g., 1024x600 where content height is ~220-260dp) as well as tall phone/tablet screens.
 *
 * Key guarantees:
 * 1. Every letter uses `Modifier.weight(1f)` inside the rail's inner content bounds, so all
 *    27 slots ALWAYS fit without vertical overflow — visual letter position == touch Y coordinate.
 * 2. A single unified `awaitEachGesture` pointer loop handles both immediate tap-on-down and
 *    continuous vertical drag scrubbing with zero gesture competition.
 * 3. Outer touch hit area is `40.dp` wide while the visual capsule stays a sleek `24.dp`,
 *    making blind automotive finger taps accurate and forgiving.
 */
@Composable
fun AlphabetIndexBar(
  availableLetters: Set<Char>,
  activeLetter: Char?,
  onSelectLetter: (Char) -> Unit,
  onActiveLetterChanged: (Char?) -> Unit,
  modifier: Modifier = Modifier
) {
  val letters = ChinesePinyinIndex.ALPHABET_INDEX_LETTERS
  val density = LocalDensity.current
  val innerVerticalPaddingDp = 4.dp
  val innerVerticalPaddingPx = remember(density) { with(density) { innerVerticalPaddingDp.toPx() } }

  var touchHeightPx by remember { mutableIntStateOf(0) }
  var isPointerActive by remember { mutableStateOf(false) }
  var dismissNonce by remember { mutableIntStateOf(0) }

  val latestAvailableLetters by rememberUpdatedState(availableLetters)
  val latestActiveLetter by rememberUpdatedState(activeLetter)
  val latestOnSelectLetter by rememberUpdatedState(onSelectLetter)
  val latestOnActiveLetterChanged by rememberUpdatedState(onActiveLetterChanged)

  LaunchedEffect(dismissNonce, isPointerActive) {
    if (!isPointerActive && latestActiveLetter != null) {
      delay(550L)
      if (!isPointerActive) {
        latestOnActiveLetterChanged(null)
      }
    }
  }

  fun selectAtY(offsetY: Float, forceEmit: Boolean) {
    val idx = computeLetterIndexForY(
      offsetY = offsetY,
      totalHeightPx = touchHeightPx.toFloat(),
      verticalPaddingPx = innerVerticalPaddingPx,
      letterCount = letters.size
    )
    if (idx < 0 || idx >= letters.size) return
    val rawLetter = letters[idx]
    val resolved = resolveNearestAvailableLetter(rawLetter, latestAvailableLetters) ?: rawLetter
    val changed = resolved != latestActiveLetter
    if (changed) {
      latestOnActiveLetterChanged(resolved)
    }
    if (changed || forceEmit) {
      latestOnSelectLetter(resolved)
    }
  }

  val indexBarDesc = stringResource(R.string.alphabet_index_cd)
  // Wide 40.dp automotive touch zone housing the compact 24.dp visual capsule
  Box(
    modifier = modifier
      .width(40.dp)
      .fillMaxHeight()
      .onSizeChanged { touchHeightPx = it.height }
      .pointerInput(Unit) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          down.consume()
          isPointerActive = true
          selectAtY(down.position.y, forceEmit = true)

          while (true) {
            val event = awaitPointerEvent()
            val activeChange = event.changes.firstOrNull { it.id == down.id }
              ?: event.changes.firstOrNull()
              ?: break
            if (!activeChange.pressed) {
              activeChange.consume()
              break
            }
            activeChange.consume()
            selectAtY(activeChange.position.y, forceEmit = false)
          }

          isPointerActive = false
          dismissNonce++
        }
      }
      .semantics { contentDescription = indexBarDesc }
      .testTag("alphabet_index_bar"),
    contentAlignment = Alignment.CenterEnd
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .width(24.dp)
        .fillMaxHeight()
        .clip(RoundedCornerShape(12.dp))
        .background(CarSurfaceVariant.copy(alpha = 0.72f))
        .border(0.7.dp, CarBorder.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
        .padding(vertical = innerVerticalPaddingDp)
    ) {
      val slotHeightDp = (maxHeight.value / letters.size.coerceAtLeast(1))
      val dynamicFontSp = (slotHeightDp * 0.78f).coerceIn(6.8f, 10.5f)
      val selectedTextColor = MaterialTheme.colorScheme.onPrimary

      Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        letters.forEach { letter ->
          val isAvailable = availableLetters.contains(letter)
          val isActive = activeLetter == letter
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(horizontal = 2.dp)
              .clip(CircleShape)
              .background(if (isActive) CarCyan else Color.Transparent)
              .testTag("alphabet_letter_$letter"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = letter.toString(),
              fontSize = dynamicFontSp.sp,
              lineHeight = (dynamicFontSp + 0.5f).sp,
              fontWeight = when {
                isActive -> FontWeight.ExtraBold
                isAvailable -> FontWeight.SemiBold
                else -> FontWeight.Normal
              },
              color = when {
                isActive -> selectedTextColor
                isAvailable -> CarTextPrimary
                else -> CarTextMuted.copy(alpha = 0.34f)
              },
              maxLines = 1,
              softWrap = false,
              style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
          }
        }
      }
    }
  }
}

/**
 * Pure coordinate-to-letter-index mapper matching the `Modifier.weight(1f)` inner rail bounds.
 * Ensures 1:1 alignment between touch Y and rendered letter slots on any screen height.
 */
internal fun computeLetterIndexForY(
  offsetY: Float,
  totalHeightPx: Float,
  verticalPaddingPx: Float,
  letterCount: Int
): Int {
  if (totalHeightPx <= 0f || letterCount <= 0) return -1
  val contentHeight = (totalHeightPx - verticalPaddingPx * 2f).coerceAtLeast(1f)
  val relativeY = (offsetY - verticalPaddingPx).coerceIn(0f, contentHeight - 0.001f)
  val fraction = relativeY / contentHeight
  return (fraction * letterCount).toInt().coerceIn(0, letterCount - 1)
}

/**
 * Floating letter indicator bubble displayed next to [AlphabetIndexBar] while scrubbing.
 */
@Composable
fun AlphabetScrubBubble(
  letter: Char?,
  modifier: Modifier = Modifier
) {
  if (letter == null) return
  Box(
    modifier = modifier
      .size(62.dp)
      .clip(CircleShape)
      .background(CarSurface.copy(alpha = 0.94f))
      .border(1.8.dp, CarCyan, CircleShape)
      .testTag("alphabet_scrub_bubble"),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = letter.toString(),
      fontSize = 28.sp,
      fontWeight = FontWeight.Bold,
      color = CarCyan
    )
  }
}

/**
 * Resolves [target] to itself if present in [availableLetters], otherwise snaps to
 * the closest available letter along the A–Z / # rail so dragging always lands smoothly.
 */
internal fun resolveNearestAvailableLetter(
  target: Char,
  availableLetters: Set<Char>
): Char? {
  if (availableLetters.isEmpty()) return null
  if (availableLetters.contains(target)) return target

  val order = ChinesePinyinIndex.ALPHABET_INDEX_LETTERS
  val targetIdx = order.indexOf(target).takeIf { it >= 0 } ?: return availableLetters.first()

  var bestLetter: Char? = null
  var bestDistance = Int.MAX_VALUE
  for (letter in availableLetters) {
    val idx = order.indexOf(letter)
    if (idx >= 0) {
      val dist = abs(idx - targetIdx)
      if (dist < bestDistance) {
        bestDistance = dist
        bestLetter = letter
      }
    }
  }
  return bestLetter
}
