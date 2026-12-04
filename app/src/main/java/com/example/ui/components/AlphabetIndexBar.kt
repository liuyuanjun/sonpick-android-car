package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ChinesePinyinIndex
import com.example.ui.theme.CarBorder
import com.example.ui.theme.CarCyan
import com.example.ui.theme.CarSurface
import com.example.ui.theme.CarSurfaceVariant
import com.example.ui.theme.CarTextMuted
import com.example.ui.theme.CarTextPrimary
import kotlinx.coroutines.delay

/**
 * Compact A–Z / # right-side quick index bar supporting both single-tap and
 * continuous vertical drag scrubbing for automotive touchscreens.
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
  var barHeightPx by remember { mutableIntStateOf(0) }
  var isDragging by remember { mutableStateOf(false) }
  var tapDismissNonce by remember { mutableIntStateOf(0) }

  LaunchedEffect(tapDismissNonce, isDragging) {
    if (!isDragging && activeLetter != null) {
      delay(650L)
      if (!isDragging) {
        onActiveLetterChanged(null)
      }
    }
  }

  fun selectAtY(offsetY: Float) {
    if (barHeightPx <= 0 || letters.isEmpty()) return
    val idx = ((offsetY / barHeightPx.toFloat()) * letters.size)
      .toInt()
      .coerceIn(0, letters.lastIndex)
    val rawLetter = letters[idx]
    val resolved = resolveNearestAvailableLetter(rawLetter, availableLetters) ?: rawLetter
    if (resolved != activeLetter) {
      onActiveLetterChanged(resolved)
    }
    onSelectLetter(resolved)
  }

  Column(
    modifier = modifier
      .width(28.dp)
      .fillMaxHeight()
      .padding(vertical = 2.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(CarSurfaceVariant.copy(alpha = 0.65f))
      .border(0.7.dp, CarBorder.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
      .onSizeChanged { barHeightPx = it.height }
      .pointerInput(availableLetters) {
        detectTapGestures { offset ->
          isDragging = false
          selectAtY(offset.y)
          tapDismissNonce++
        }
      }
      .pointerInput(availableLetters) {
        detectVerticalDragGestures(
          onDragStart = { offset ->
            isDragging = true
            selectAtY(offset.y)
          },
          onVerticalDrag = { change, _ ->
            change.consume()
            selectAtY(change.position.y)
          },
          onDragEnd = {
            isDragging = false
            onActiveLetterChanged(null)
          },
          onDragCancel = {
            isDragging = false
            onActiveLetterChanged(null)
          }
        )
      }
      .padding(vertical = 3.dp)
      .semantics { contentDescription = "字母快速定位条" }
      .testTag("alphabet_index_bar"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.SpaceEvenly
  ) {
    val selectedTextColor = MaterialTheme.colorScheme.onPrimary
    letters.forEach { letter ->
      val isAvailable = availableLetters.contains(letter)
      val isActive = activeLetter == letter
      Box(
        modifier = Modifier
          .size(width = 22.dp, height = 14.dp)
          .clip(CircleShape)
          .background(if (isActive) CarCyan else Color.Transparent)
          .testTag("alphabet_letter_$letter"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = letter.toString(),
          fontSize = 9.sp,
          lineHeight = 10.sp,
          fontWeight = when {
            isActive -> FontWeight.ExtraBold
            isAvailable -> FontWeight.SemiBold
            else -> FontWeight.Normal
          },
          color = when {
            isActive -> selectedTextColor
            isAvailable -> CarTextPrimary
            else -> CarTextMuted.copy(alpha = 0.35f)
          }
        )
      }
    }
  }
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
      val dist = kotlin.math.abs(idx - targetIdx)
      if (dist < bestDistance) {
        bestDistance = dist
        bestLetter = letter
      }
    }
  }
  return bestLetter
}
