package com.liuyuanjun.sonpick.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Pure Kotlin ISO/IEC 18004 QR Code matrix generator (Versions 1–6, Byte Mode, ECC Level M).
 *
 * Zero third-party dependencies, 100% offline, Android API 21+ compatible.
 * Supports UTF-8 payloads up to 106 bytes — ample for LAN pairing URLs such as
 * `http://192.168.123.234:54321/?t=a1b2c3d4e5f6` (~44 bytes -> Version 3-M, 29x29 modules).
 */
object QrCodeMatrixGenerator {

  data class QrMatrix(
    val version: Int,
    val size: Int,
    val modules: Array<BooleanArray>
  ) {
    operator fun get(x: Int, y: Int): Boolean = modules[y][x]
  }

  private data class VersionSpec(
    val version: Int,
    val totalDataBytes: Int,
    val blocks: Int,
    val dataBytesPerBlock: Int,
    val ecBytesPerBlock: Int,
    val alignmentPositions: IntArray
  )

  // ISO/IEC 18004 Table 9 for Error Correction Level M (Versions 1..6)
  private val VERSION_SPECS_M = arrayOf(
    VersionSpec(1, 16, 1, 16, 10, intArrayOf()),
    VersionSpec(2, 28, 1, 28, 16, intArrayOf(6, 18)),
    VersionSpec(3, 44, 1, 44, 26, intArrayOf(6, 22)),
    VersionSpec(4, 64, 2, 32, 18, intArrayOf(6, 26)),
    VersionSpec(5, 86, 2, 43, 24, intArrayOf(6, 30)),
    VersionSpec(6, 108, 4, 27, 16, intArrayOf(6, 34))
  )

  // GF(256) log/antilog tables with primitive polynomial 0x11D
  private val GF_EXP = IntArray(512)
  private val GF_LOG = IntArray(256)

  init {
    var x = 1
    for (i in 0 until 255) {
      GF_EXP[i] = x
      GF_LOG[x] = i
      x = x shl 1
      if ((x and 0x100) != 0) {
        x = x xor 0x11D
      }
    }
    for (i in 255 until 512) {
      GF_EXP[i] = GF_EXP[i - 255]
    }
  }

  /**
   * Encodes [text] as a scannable QR Code matrix (ECC Level M). Returns null if payload exceeds
   * Version 6-M byte capacity (106 bytes).
   */
  fun encode(text: String): QrMatrix? {
    val payload = text.toByteArray(Charsets.UTF_8)
    // Byte mode overhead for Versions 1..6: 4-bit mode + 8-bit length = 12 bits -> 2 bytes
    val spec = VERSION_SPECS_M.firstOrNull { payload.size <= it.totalDataBytes - 2 } ?: return null
    val size = spec.version * 4 + 17

    val dataCodewords = buildDataCodewords(payload, spec.totalDataBytes)
    val interleaved = addErrorCorrectionAndInterleave(dataCodewords, spec)

    val isFunction = Array(size) { BooleanArray(size) }
    val baseModules = Array(size) { BooleanArray(size) }
    drawFunctionPatterns(spec, size, baseModules, isFunction)
    placeDataBits(interleaved, size, baseModules, isFunction)

    // Pick best mask pattern (0..7) by ISO/IEC 18004 penalty score
    var bestMask = 0
    var bestPenalty = Int.MAX_VALUE
    var bestGrid: Array<BooleanArray>? = null

    for (mask in 0 until 8) {
      val candidate = Array(size) { y -> baseModules[y].clone() }
      applyMask(mask, size, candidate, isFunction)
      drawFormatBits(mask, size, candidate)
      val penalty = computePenaltyScore(candidate, size)
      if (penalty < bestPenalty) {
        bestPenalty = penalty
        bestMask = mask
        bestGrid = candidate
      }
    }

    val finalGrid = bestGrid ?: baseModules
    // Ensure format bits match bestMask
    drawFormatBits(bestMask, size, finalGrid)
    return QrMatrix(version = spec.version, size = size, modules = finalGrid)
  }

  /**
   * Computes 15-bit BCH(15,5) format information for ECC Level M (00) and [maskPattern] (0..7).
   */
  internal fun computeFormatBitsLevelM(maskPattern: Int): Int {
    // ECC Level M format indicator bits = 00
    val data = (0b00 shl 3) or (maskPattern and 0b111)
    var rem = data
    repeat(10) {
      rem = (rem shl 1) xor (((rem ushr 9) and 1) * 0x537)
    }
    val bits = ((data shl 10) or rem) xor 0x5412
    return bits and 0x7FFF
  }

  private fun buildDataCodewords(payload: ByteArray, totalDataBytes: Int): IntArray {
    val totalBits = totalDataBytes * 8
    val bits = BooleanArray(totalBits)
    var bitPos = 0

    fun appendBits(value: Int, count: Int) {
      for (i in count - 1 downTo 0) {
        if (bitPos < totalBits) {
          bits[bitPos++] = ((value ushr i) and 1) != 0
        }
      }
    }

    // Mode indicator: Byte mode = 0100
    appendBits(0b0100, 4)
    // Character count indicator: 8 bits for versions 1..9
    appendBits(payload.size, 8)
    // Payload bytes
    for (b in payload) {
      appendBits(b.toInt() and 0xFF, 8)
    }
    // Terminator (up to 4 zero bits)
    val terminatorLen = minOf(4, totalBits - bitPos)
    appendBits(0, terminatorLen)
    // Pad to byte boundary
    while (bitPos % 8 != 0 && bitPos < totalBits) {
      bitPos++
    }
    // Pad codewords alternating 0xEC and 0x11
    var padToggle = true
    while (bitPos < totalBits) {
      appendBits(if (padToggle) 0xEC else 0x11, 8)
      padToggle = !padToggle
    }

    val result = IntArray(totalDataBytes)
    for (i in 0 until totalDataBytes) {
      var v = 0
      for (b in 0 until 8) {
        v = (v shl 1) or if (bits[i * 8 + b]) 1 else 0
      }
      result[i] = v
    }
    return result
  }

  private fun addErrorCorrectionAndInterleave(data: IntArray, spec: VersionSpec): IntArray {
    val generator = buildRsGeneratorPoly(spec.ecBytesPerBlock)
    val dataBlocks = Array(spec.blocks) { blockIdx ->
      IntArray(spec.dataBytesPerBlock) { i ->
        data[blockIdx * spec.dataBytesPerBlock + i]
      }
    }
    val ecBlocks = Array(spec.blocks) { blockIdx ->
      computeRsRemainder(dataBlocks[blockIdx], generator, spec.ecBytesPerBlock)
    }

    val totalCodewords = spec.blocks * (spec.dataBytesPerBlock + spec.ecBytesPerBlock)
    val out = IntArray(totalCodewords)
    var outIdx = 0
    for (i in 0 until spec.dataBytesPerBlock) {
      for (b in 0 until spec.blocks) {
        out[outIdx++] = dataBlocks[b][i]
      }
    }
    for (i in 0 until spec.ecBytesPerBlock) {
      for (b in 0 until spec.blocks) {
        out[outIdx++] = ecBlocks[b][i]
      }
    }
    return out
  }

  private fun gfMul(a: Int, b: Int): Int {
    if (a == 0 || b == 0) return 0
    return GF_EXP[GF_LOG[a] + GF_LOG[b]]
  }

  private fun buildRsGeneratorPoly(degree: Int): IntArray {
    // Polynomial coefficients from highest degree down to constant term, excluding leading 1
    var poly = IntArray(1) { 1 }
    for (i in 0 until degree) {
      val root = GF_EXP[i]
      val next = IntArray(poly.size + 1)
      for (j in poly.indices) {
        next[j] = next[j] xor poly[j]
        next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
      }
      poly = next
    }
    // Return terms after leading x^degree coefficient
    return poly.copyOfRange(1, poly.size)
  }

  private fun computeRsRemainder(data: IntArray, generator: IntArray, ecLen: Int): IntArray {
    val rem = IntArray(ecLen)
    for (byteVal in data) {
      val factor = byteVal xor rem[0]
      System.arraycopy(rem, 1, rem, 0, ecLen - 1)
      rem[ecLen - 1] = 0
      if (factor != 0) {
        for (i in 0 until ecLen) {
          rem[i] = rem[i] xor gfMul(generator[i], factor)
        }
      }
    }
    return rem
  }

  private fun drawFunctionPatterns(
    spec: VersionSpec,
    size: Int,
    modules: Array<BooleanArray>,
    isFunction: Array<BooleanArray>
  ) {
    fun setFunc(x: Int, y: Int, dark: Boolean) {
      if (x in 0 until size && y in 0 until size) {
        modules[y][x] = dark
        isFunction[y][x] = true
      }
    }

    // Timing patterns (row 6 and col 6)
    for (i in 0 until size) {
      setFunc(6, i, i % 2 == 0)
      setFunc(i, 6, i % 2 == 0)
    }

    // 3 Finder patterns + separators
    fun drawFinder(cx: Int, cy: Int) {
      for (dy in -4..4) {
        for (dx in -4..4) {
          val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
          val x = cx + dx
          val y = cy + dy
          if (x in 0 until size && y in 0 until size) {
            val dark = dist != 2 && dist != 4
            setFunc(x, y, dark)
          }
        }
      }
    }
    drawFinder(3, 3)
    drawFinder(size - 4, 3)
    drawFinder(3, size - 4)

    // Alignment patterns (Versions 2..6)
    val pos = spec.alignmentPositions
    for (cy in pos) {
      for (cx in pos) {
        // Skip overlap with 3 finder corners
        val nearTopLeft = cx == 6 && cy == 6
        val nearTopRight = cx == pos.last() && cy == 6
        val nearBottomLeft = cx == 6 && cy == pos.last()
        if (nearTopLeft || nearTopRight || nearBottomLeft) continue
        for (dy in -2..2) {
          for (dx in -2..2) {
            val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
            setFunc(cx + dx, cy + dy, dist != 1)
          }
        }
      }
    }

    // Reserve format information areas (actual bits drawn after masking)
    for (i in 0..8) {
      if (i != 6) {
        setFunc(8, i, false)
        setFunc(i, 8, false)
      }
    }
    for (i in 0..7) {
      setFunc(size - 1 - i, 8, false)
      if (i < 7) setFunc(8, size - 1 - i, false)
    }
    // Fixed dark module at (8, 4 * version + 9) == (8, size - 8)
    setFunc(8, size - 8, true)
  }

  private fun placeDataBits(
    codewords: IntArray,
    size: Int,
    modules: Array<BooleanArray>,
    isFunction: Array<BooleanArray>
  ) {
    val totalBits = codewords.size * 8
    var bitIdx = 0
    var upward = true
    var right = size - 1

    while (right >= 1) {
      if (right == 6) right = 5 // Skip vertical timing column
      for (vert in 0 until size) {
        val y = if (upward) size - 1 - vert else vert
        for (j in 0 until 2) {
          val x = right - j
          if (!isFunction[y][x]) {
            val dark = if (bitIdx < totalBits) {
              ((codewords[bitIdx ushr 3] ushr (7 - (bitIdx and 7))) and 1) != 0
            } else {
              false
            }
            modules[y][x] = dark
            bitIdx++
          }
        }
      }
      upward = !upward
      right -= 2
    }
  }

  private fun applyMask(
    mask: Int,
    size: Int,
    modules: Array<BooleanArray>,
    isFunction: Array<BooleanArray>
  ) {
    for (y in 0 until size) {
      for (x in 0 until size) {
        if (isFunction[y][x]) continue
        val invert = when (mask) {
          0 -> (x + y) % 2 == 0
          1 -> y % 2 == 0
          2 -> x % 3 == 0
          3 -> (x + y) % 3 == 0
          4 -> (x / 3 + y / 2) % 2 == 0
          5 -> (x * y) % 2 + (x * y) % 3 == 0
          6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
          7 -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
          else -> false
        }
        if (invert) {
          modules[y][x] = !modules[y][x]
        }
      }
    }
  }

  private fun drawFormatBits(mask: Int, size: Int, modules: Array<BooleanArray>) {
    val bits = computeFormatBitsLevelM(mask)
    // Copy 1: around top-left finder
    for (i in 0..5) modules[8][i] = ((bits ushr (14 - i)) and 1) != 0
    modules[8][7] = ((bits ushr 8) and 1) != 0
    modules[8][8] = ((bits ushr 7) and 1) != 0
    modules[7][8] = ((bits ushr 6) and 1) != 0
    for (i in 0..5) modules[5 - i][8] = ((bits ushr (5 - i)) and 1) != 0

    // Copy 2: bottom-left vertical & top-right horizontal
    for (i in 0..6) modules[size - 1 - i][8] = ((bits ushr (14 - i)) and 1) != 0
    modules[size - 8][8] = true // Fixed dark module
    for (i in 0..7) modules[8][size - 8 + i] = ((bits ushr (7 - i)) and 1) != 0
  }

  private fun computePenaltyScore(modules: Array<BooleanArray>, size: Int): Int {
    var score = 0
    // Rule 1: adjacent runs of 5+ same-color modules
    for (y in 0 until size) {
      var runColor = modules[y][0]
      var runLen = 1
      for (x in 1 until size) {
        if (modules[y][x] == runColor) {
          runLen++
        } else {
          if (runLen >= 5) score += 3 + (runLen - 5)
          runColor = modules[y][x]
          runLen = 1
        }
      }
      if (runLen >= 5) score += 3 + (runLen - 5)
    }
    for (x in 0 until size) {
      var runColor = modules[0][x]
      var runLen = 1
      for (y in 1 until size) {
        if (modules[y][x] == runColor) {
          runLen++
        } else {
          if (runLen >= 5) score += 3 + (runLen - 5)
          runColor = modules[y][x]
          runLen = 1
        }
      }
      if (runLen >= 5) score += 3 + (runLen - 5)
    }
    // Rule 2: 2x2 uniform blocks
    for (y in 0 until size - 1) {
      for (x in 0 until size - 1) {
        val c = modules[y][x]
        if (c == modules[y][x + 1] && c == modules[y + 1][x] && c == modules[y + 1][x + 1]) {
          score += 3
        }
      }
    }
    // Rule 4: dark ratio balance
    var darkCount = 0
    for (y in 0 until size) {
      for (x in 0 until size) {
        if (modules[y][x]) darkCount++
      }
    }
    val total = size * size
    val percentDiff = kotlin.math.abs(darkCount * 100 - total * 50) / total
    score += (percentDiff / 5) * 10
    return score
  }
}

/**
 * Crisp white-quiet-zone QR Code Canvas renderer (zero external deps, API 21+ safe).
 */
@Composable
fun QrCodeCanvas(
  content: String,
  modifier: Modifier = Modifier
) {
  val matrix = remember(content) { QrCodeMatrixGenerator.encode(content) }
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(Color.White)
      .padding(10.dp)
      .testTag("lan_pairing_qr_canvas")
  ) {
    if (matrix != null) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cellSize = minOf(size.width, size.height) / matrix.size.toFloat()
        val offsetX = (size.width - cellSize * matrix.size) * 0.5f
        val offsetY = (size.height - cellSize * matrix.size) * 0.5f
        for (y in 0 until matrix.size) {
          for (x in 0 until matrix.size) {
            if (matrix[x, y]) {
              drawRect(
                color = Color(0xFF0A1018),
                topLeft = Offset(offsetX + x * cellSize, offsetY + y * cellSize),
                size = Size(cellSize + 0.5f, cellSize + 0.5f)
              )
            }
          }
        }
      }
    }
  }
}
