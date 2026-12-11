package com.liuyuanjun.sonpick.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.lyric.LrcParser
import com.liuyuanjun.sonpick.model.LyricFontSize
import com.liuyuanjun.sonpick.model.LyricLine
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import java.util.Locale

/**
 * 无边框车载歌词流视图。
 * 支持双语歌词翻译展示、点击歌词跳转、以及歌词时间轴微调（±0.5s）。
 */
@Composable
fun LyricView(
  lyrics: List<LyricLine>,
  currentPositionSec: Float,
  isPlaying: Boolean,
  onSeekTo: (Float) -> Unit,
  lyricOffsetMs: Long = 0L,
  onAdjustOffset: (Long) -> Unit = {},
  onResetOffset: () -> Unit = {},
  lyricFontSize: LyricFontSize = LyricFontSize.MEDIUM,
  onCycleLyricFontSize: () -> Unit = {},
  isLiteMode: Boolean = false,
  isCoverAmbienceSkin: Boolean = false,
  coverHighlightColor: Color? = null,
  alignStart: Boolean = false,
  modifier: Modifier = Modifier
) {
  val carTheme = LocalCarTheme.current
  val themePrimary = coverHighlightColor ?: carTheme.primary
  val chipBg = if (isCoverAmbienceSkin) Color.Black.copy(alpha = 0.22f) else CarSurfaceVariant.copy(alpha = 0.6f)
  val chipMutedBg = if (isCoverAmbienceSkin) Color.Black.copy(alpha = 0.16f) else CarSurfaceVariant.copy(alpha = 0.4f)
  val chipTextSecondary = if (isCoverAmbienceSkin) Color.White.copy(alpha = 0.84f) else CarTextSecondary
  val chipTextMuted = if (isCoverAmbienceSkin) Color.White.copy(alpha = 0.66f) else CarTextMuted
  val inactiveLyricColor = if (isCoverAmbienceSkin) Color.White.copy(alpha = 0.56f) else CarTextSecondary.copy(alpha = 0.65f)
  val activeTranslationColor = if (isCoverAmbienceSkin) Color.White.copy(alpha = 0.92f) else CarAmber.copy(alpha = 0.95f)
  val inactiveTranslationColor = if (isCoverAmbienceSkin) Color.White.copy(alpha = 0.45f) else CarTextMuted.copy(alpha = 0.5f)
  val lyricTextAlign = if (alignStart) TextAlign.Start else TextAlign.Center
  val lyricHorizontalAlignment = if (alignStart) Alignment.Start else Alignment.CenterHorizontally

  val listState = rememberLazyListState()

  // 仅在用户主动手指拖动歌词时暂停自动居中 4 秒（忽略程序化 animateScrollToItem，防止打断连续歌词滚动）
  val isUserDragged by listState.interactionSource.collectIsDraggedAsState()
  var manualScrollHoldUntilMs by remember { mutableLongStateOf(0L) }
  LaunchedEffect(isUserDragged) {
    if (isUserDragged) {
      manualScrollHoldUntilMs = Long.MAX_VALUE
    } else if (manualScrollHoldUntilMs == Long.MAX_VALUE) {
      manualScrollHoldUntilMs = System.currentTimeMillis() + 4_000L
    }
  }

  // 应用歌词偏移量（正值表示歌词延后，因此等效播放时间减去偏移）
  val effectivePositionSec = (currentPositionSec - lyricOffsetMs / 1000f).coerceAtLeast(0f)

  // O(log N) 二分查找当前正在播放的歌词行索引
  val activeIndex = remember(lyrics, effectivePositionSec) {
    LrcParser.findActiveIndex(lyrics, effectivePositionSec).coerceAtLeast(0)
  }

  // 当高亮歌词变化且用户未在手动滑动时自动滚动居中
  LaunchedEffect(activeIndex, lyrics) {
    if (
      lyrics.isNotEmpty() &&
      activeIndex in lyrics.indices &&
      !isUserDragged &&
      System.currentTimeMillis() >= manualScrollHoldUntilMs
    ) {
      listState.animateScrollToItem(
        index = (activeIndex - 1).coerceAtLeast(0)
      )
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 14.dp, vertical = 4.dp)
  ) {
    // 顶部栏：歌词时间偏移微调 + 音频频谱指示器
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 4.dp, end = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (lyrics.isNotEmpty()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Box(
            modifier = Modifier
              .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable { onAdjustOffset(-500L) }
              .testTag("lyric_offset_minus_btn"),
            contentAlignment = Alignment.Center
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(chipBg)
                .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
              Text(
                text = "-0.5s",
                fontSize = 11.sp,
                color = chipTextSecondary,
                fontWeight = FontWeight.Medium
              )
            }
          }

          Box(
            modifier = Modifier
              .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable(enabled = lyricOffsetMs != 0L) { onResetOffset() }
              .testTag("lyric_offset_reset_btn"),
            contentAlignment = Alignment.Center
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(
                  if (lyricOffsetMs != 0L) themePrimary.copy(alpha = 0.22f)
                  else chipMutedBg
                )
                .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
              val offsetSecText = if (lyricOffsetMs == 0L) {
                stringResource(R.string.lyric_sync_title)
              } else {
                val sign = if (lyricOffsetMs > 0) "+" else ""
                "${sign}${String.format(Locale.US, "%.1f", lyricOffsetMs / 1000f)}s"
              }
              Text(
                text = offsetSecText,
                fontSize = 11.sp,
                color = if (lyricOffsetMs != 0L) themePrimary else chipTextMuted,
                fontWeight = FontWeight.Medium
              )
            }
          }

          Box(
            modifier = Modifier
              .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable { onAdjustOffset(500L) }
              .testTag("lyric_offset_plus_btn"),
            contentAlignment = Alignment.Center
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(chipBg)
                .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
              Text(
                text = "+0.5s",
                fontSize = 11.sp,
                color = chipTextSecondary,
                fontWeight = FontWeight.Medium
              )
            }
          }

          Box(
            modifier = Modifier
              .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable { onCycleLyricFontSize() }
              .testTag("lyric_font_size_btn"),
            contentAlignment = Alignment.Center
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (isCoverAmbienceSkin) Color.Black.copy(alpha = 0.22f) else themePrimary.copy(alpha = 0.14f))
                .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
              Text(
                text = stringResource(R.string.lyric_font_size_chip, stringResource(lyricFontSize.labelRes)),
                fontSize = 11.sp,
                color = themePrimary,
                fontWeight = FontWeight.Medium
              )
            }
          }
        }
      } else {
        Spacer(modifier = Modifier.width(1.dp))
      }

      AnimatedAudioSpectrum(
        isPlaying = isPlaying,
        isLiteMode = isLiteMode,
        barColor = themePrimary
      )
    }

    if (lyrics.isEmpty()) {
      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = stringResource(R.string.lyric_no_lyrics_title),
          fontSize = 15.sp,
          color = chipTextMuted
        )
      }
    } else {
      LazyColumn(
        state = listState,
        modifier = Modifier
          .fillMaxSize()
          .testTag("lyric_list"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = lyricHorizontalAlignment
      ) {
        itemsIndexed(
          items = lyrics,
          key = { index, lyric -> "${index}_${lyric.timeSec}" }
        ) { index, lyric ->
          val isActive = index == activeIndex

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(
                when {
                  !isActive -> Color.Transparent
                  isCoverAmbienceSkin -> Color.Black.copy(alpha = 0.14f)
                  else -> themePrimary.copy(alpha = 0.12f)
                }
              )
              .clickable {
                manualScrollHoldUntilMs = 0L
                onSeekTo(lyric.timeSec)
              }
              .padding(
                horizontal = if (alignStart) 12.dp else 16.dp,
                vertical = if (isActive) 10.dp else 4.dp
              ),
            horizontalAlignment = lyricHorizontalAlignment
          ) {
            Text(
              text = lyric.text,
              fontSize = if (isActive) lyricFontSize.activeSp.sp else lyricFontSize.inactiveSp.sp,
              fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
              color = if (isActive) themePrimary else inactiveLyricColor,
              textAlign = lyricTextAlign,
              lineHeight = if (isActive) (lyricFontSize.activeSp + 8f).sp else (lyricFontSize.inactiveSp + 7.5f).sp
            )

            if (!lyric.translation.isNullOrBlank()) {
              Spacer(modifier = Modifier.height(3.dp))
              Text(
                text = lyric.translation,
                fontSize = if (isActive) lyricFontSize.translationActiveSp.sp else lyricFontSize.translationInactiveSp.sp,
                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Light,
                color = if (isActive) activeTranslationColor else inactiveTranslationColor,
                textAlign = lyricTextAlign
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun AnimatedAudioSpectrum(
  isPlaying: Boolean,
  isLiteMode: Boolean = false,
  barColor: Color? = null,
  modifier: Modifier = Modifier
) {
  val themePrimary = barColor ?: LocalCarTheme.current.primary
  val heights = if (isPlaying && !isLiteMode) {
    val infiniteTransition = rememberInfiniteTransition(label = "spectrum")

    val bar1 by infiniteTransition.animateFloat(
      initialValue = 0.3f,
      targetValue = 0.9f,
      animationSpec = infiniteRepeatable(
        animation = tween(400, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "bar1"
    )
    val bar2 by infiniteTransition.animateFloat(
      initialValue = 0.8f,
      targetValue = 0.2f,
      animationSpec = infiniteRepeatable(
        animation = tween(320, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "bar2"
    )
    val bar3 by infiniteTransition.animateFloat(
      initialValue = 0.4f,
      targetValue = 1.0f,
      animationSpec = infiniteRepeatable(
        animation = tween(550, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "bar3"
    )
    val bar4 by infiniteTransition.animateFloat(
      initialValue = 0.9f,
      targetValue = 0.35f,
      animationSpec = infiniteRepeatable(
        animation = tween(380, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "bar4"
    )
    floatArrayOf(bar1, bar2, bar3, bar4)
  } else if (isPlaying) {
    STATIC_PLAYING_SPECTRUM
  } else {
    STATIC_IDLE_SPECTRUM
  }

  Row(
    modifier = modifier.height(18.dp),
    verticalAlignment = Alignment.Bottom,
    horizontalArrangement = Arrangement.spacedBy(3.dp)
  ) {
    heights.forEach { h ->
      Box(
        modifier = Modifier
          .width(3.dp)
          .height((18 * h).dp)
          .clip(RoundedCornerShape(2.dp))
          .background(themePrimary)
      )
    }
  }
}

private val STATIC_PLAYING_SPECTRUM = floatArrayOf(0.55f, 0.85f, 0.65f, 0.45f)
private val STATIC_IDLE_SPECTRUM = floatArrayOf(0.2f, 0.2f, 0.2f, 0.2f)
