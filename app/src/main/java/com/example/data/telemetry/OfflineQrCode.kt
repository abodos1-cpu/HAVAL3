package com.example.data.telemetry

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level M, Versions 1..10).
 * Supports up to 213 UTF-8 bytes 100% offline with zero external library dependencies.
 */
data class OfflineQrMatrix(
    val version: Int,
    val size: Int,
    val modules: BooleanArray
) {
    fun isDark(x: Int, y: Int): Boolean {
        if (x !in 0 until size || y !in 0 until size) return false
        return modules[y * size + x]
    }
}

object OfflineQrEncoder {

    // ECC Level M specification for QR Versions 1..10 (ISO/IEC 18004 Table 9):
    // (version, totalCodewords, eccPerBlock, group1Blocks, group1DataCws, group2Blocks, group2DataCws)
    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val eccPerBlock: Int,
        val g1Blocks: Int,
        val g1DataCws: Int,
        val g2Blocks: Int,
        val g2DataCws: Int
    ) {
        val totalDataCodewords: Int get() = g1Blocks * g1DataCws + g2Blocks * g2DataCws
        val size: Int get() = version * 4 + 17
    }

    private val ECC_M_SPECS = listOf(
        VersionSpec(1, 26, 10, 1, 16, 0, 0),
        VersionSpec(2, 44, 16, 1, 28, 0, 0),
        VersionSpec(3, 70, 26, 1, 44, 0, 0),
        VersionSpec(4, 100, 18, 2, 32, 0, 0),
        VersionSpec(5, 134, 24, 2, 43, 0, 0),
        VersionSpec(6, 172, 16, 4, 27, 0, 0),
        VersionSpec(7, 196, 18, 4, 31, 0, 0),
        VersionSpec(8, 242, 22, 2, 38, 2, 39),
        VersionSpec(9, 292, 22, 3, 36, 2, 37),
        VersionSpec(10, 346, 26, 4, 43, 1, 44)
    )

    // Alignment pattern center coordinates (ISO/IEC 18004 Annex E) for Versions 1..10
    private val ALIGNMENT_POSITIONS = arrayOf(
        intArrayOf(),                    // V1
        intArrayOf(6, 18),               // V2
        intArrayOf(6, 22),               // V3
        intArrayOf(6, 26),               // V4
        intArrayOf(6, 30),               // V5
        intArrayOf(6, 34),               // V6
        intArrayOf(6, 22, 38),           // V7
        intArrayOf(6, 24, 42),           // V8
        intArrayOf(6, 26, 46),           // V9
        intArrayOf(6, 28, 50)            // V10
    )

    // Precomputed GF(256) exp & log tables for primitive polynomial 0x11D
    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if (x >= 256) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            gfExp[i] = gfExp[i - 255]
        }
    }

    /**
     * Encodes [text] into a standard scannable QR code matrix (ECC Level M).
     * Returns null if [text] is blank or exceeds Version 10 Byte-mode capacity (213 bytes).
     */
    fun encode(text: String): OfflineQrMatrix? {
        if (text.isEmpty()) return null
        val payload = text.toByteArray(Charsets.UTF_8)
        val spec = ECC_M_SPECS.firstOrNull { candidate ->
            val charCountBits = if (candidate.version <= 9) 8 else 16
            val requiredBits = 4 + charCountBits + payload.size * 8
            requiredBits <= candidate.totalDataCodewords * 8
        } ?: return null

        val dataCodewords = buildDataCodewords(payload, spec)
        val interleaved = buildInterleavedCodewords(dataCodewords, spec)
        return renderMatrix(spec, interleaved)
    }

    private fun buildDataCodewords(payload: ByteArray, spec: VersionSpec): IntArray {
        val bits = ArrayList<Int>(spec.totalDataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }

        // Byte mode indicator (0100)
        appendBits(0b0100, 4)
        // Character count indicator (8 bits for V1..9, 16 bits for V10)
        val countBits = if (spec.version <= 9) 8 else 16
        appendBits(payload.size, countBits)
        // Payload bytes
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val capacityBits = spec.totalDataCodewords * 8
        // Terminator up to 4 zero bits
        val terminator = (capacityBits - bits.size).coerceAtMost(4)
        repeat(terminator) { bits.add(0) }
        // Pad to byte boundary
        while (bits.size % 8 != 0) bits.add(0)

        val codewords = IntArray(spec.totalDataCodewords)
        var cwIdx = 0
        var bitPos = 0
        while (bitPos < bits.size && cwIdx < codewords.size) {
            var byteVal = 0
            for (k in 0 until 8) {
                byteVal = (byteVal shl 1) or bits[bitPos++]
            }
            codewords[cwIdx++] = byteVal
        }

        // Pad codewords alternating 0xEC, 0x11
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (cwIdx < codewords.size) {
            codewords[cwIdx++] = padBytes[padIdx and 1]
            padIdx++
        }
        return codewords
    }

    private fun buildInterleavedCodewords(data: IntArray, spec: VersionSpec): IntArray {
        val totalBlocks = spec.g1Blocks + spec.g2Blocks
        val dataBlocks = ArrayList<IntArray>(totalBlocks)
        val eccBlocks = ArrayList<IntArray>(totalBlocks)
        val generator = reedSolomonGenerator(spec.eccPerBlock)

        var offset = 0
        repeat(spec.g1Blocks) {
            val block = data.copyOfRange(offset, offset + spec.g1DataCws)
            offset += spec.g1DataCws
            dataBlocks.add(block)
            eccBlocks.add(reedSolomonCompute(block, generator, spec.eccPerBlock))
        }
        repeat(spec.g2Blocks) {
            val block = data.copyOfRange(offset, offset + spec.g2DataCws)
            offset += spec.g2DataCws
            dataBlocks.add(block)
            eccBlocks.add(reedSolomonCompute(block, generator, spec.eccPerBlock))
        }

        val result = IntArray(spec.totalCodewords)
        var out = 0
        val maxDataLen = maxOf(spec.g1DataCws, spec.g2DataCws)
        for (i in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (i < block.size) result[out++] = block[i]
            }
        }
        for (i in 0 until spec.eccPerBlock) {
            for (ecc in eccBlocks) {
                result[out++] = ecc[i]
            }
        }
        return result
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return gfExp[gfLog[a] + gfLog[b]]
    }

    private fun reedSolomonGenerator(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val factor = gfExp[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun reedSolomonCompute(data: IntArray, generator: IntArray, eccLen: Int): IntArray {
        val rem = IntArray(eccLen)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, eccLen - 1)
            rem[eccLen - 1] = 0
            if (factor != 0) {
                for (j in 0 until eccLen) {
                    rem[j] = rem[j] xor gfMul(generator[j + 1], factor)
                }
            }
        }
        return rem
    }

    private fun renderMatrix(spec: VersionSpec, codewords: IntArray): OfflineQrMatrix {
        val size = spec.size
        val baseModules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        fun setFunc(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                val idx = y * size + x
                baseModules[idx] = dark
                isFunction[idx] = true
            }
        }

        // 1. Finder patterns (top-left, top-right, bottom-left) + 1-module separators
        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val x = cx + dx
                    val y = cy + dy
                    if (x !in 0 until size || y !in 0 until size) continue
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    val dark = dist != 2 && dist != 4
                    setFunc(x, y, dark)
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        // 2. Alignment patterns (V >= 2)
        val alignCoords = ALIGNMENT_POSITIONS[spec.version - 1]
        for (ay in alignCoords) {
            for (ax in alignCoords) {
                // Skip if overlapping any of the 3 finder patterns
                val overlapsTopLeft = ax <= 8 && ay <= 8
                val overlapsTopRight = ax >= size - 9 && ay <= 8
                val overlapsBottomLeft = ax <= 8 && ay >= size - 9
                if (overlapsTopLeft || overlapsTopRight || overlapsBottomLeft) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setFunc(ax + dx, ay + dy, dist != 1)
                    }
                }
            }
        }

        // 3. Timing patterns (row 6 and col 6)
        for (i in 8 until size - 8) {
            if (!isFunction[6 * size + i]) setFunc(i, 6, (i % 2) == 0)
            if (!isFunction[i * size + 6]) setFunc(6, i, (i % 2) == 0)
        }

        // 4. Dark module at (8, 4*version + 9)
        setFunc(8, 4 * spec.version + 9, true)

        // 5. Reserve format information modules (filled after mask selection)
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

        // 6. Version information bits for V >= 7 (BCH 18,6)
        if (spec.version >= 7) {
            val verBits = computeVersionBits(spec.version)
            for (i in 0 until 18) {
                val dark = ((verBits ushr i) and 1) != 0
                val a = size - 11 + (i % 3)
                val b = i / 3
                setFunc(a, b, dark)
                setFunc(b, a, dark)
            }
        }

        // 7. Place data + ECC codeword bits in standard 2-column zigzag order
        var bitIdx = 0
        val totalBits = codewords.size * 8
        var upward = true
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5 // Skip vertical timing column
            for (step in 0 until size) {
                val y = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val x = right - dx
                    val idx = y * size + x
                    if (!isFunction[idx]) {
                        val bit = if (bitIdx < totalBits) {
                            ((codewords[bitIdx ushr 3] ushr (7 - (bitIdx and 7))) and 1) != 0
                        } else {
                            false
                        }
                        baseModules[idx] = bit
                        bitIdx++
                    }
                }
            }
            upward = !upward
            right -= 2
        }

        // 8. Try all 8 standard masks and pick the lowest penalty score
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestModules = baseModules
        for (mask in 0..7) {
            val candidate = baseModules.copyOf()
            applyMask(candidate, isFunction, size, mask)
            applyFormatBits(candidate, size, eccLevelBits = 0b00, mask = mask) // 0b00 = ECC Level M
            val penalty = computePenaltyScore(candidate, size)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestModules = candidate
            }
        }

        // Ensure final format bits are cleanly applied on bestModules
        applyFormatBits(bestModules, size, eccLevelBits = 0b00, mask = bestMask)
        return OfflineQrMatrix(version = spec.version, size = size, modules = bestModules)
    }

    private fun applyMask(modules: BooleanArray, isFunction: BooleanArray, size: Int, mask: Int) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val idx = y * size + x
                if (isFunction[idx]) continue
                val invert = when (mask) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> ((y / 2) + (x / 3)) % 2 == 0
                    5 -> ((x * y) % 2) + ((x * y) % 3) == 0
                    6 -> ((((x * y) % 2) + ((x * y) % 3)) % 2) == 0
                    7 -> ((((x + y) % 2) + ((x * y) % 3)) % 2) == 0
                    else -> false
                }
                if (invert) modules[idx] = !modules[idx]
            }
        }
    }

    private fun applyFormatBits(modules: BooleanArray, size: Int, eccLevelBits: Int, mask: Int) {
        val data = (eccLevelBits shl 3) or (mask and 0b111)
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        // First copy around top-left finder
        for (i in 0..5) modules[i * size + 8] = ((bits ushr i) and 1) != 0
        modules[7 * size + 8] = ((bits ushr 6) and 1) != 0
        modules[8 * size + 8] = ((bits ushr 7) and 1) != 0
        modules[8 * size + 7] = ((bits ushr 8) and 1) != 0
        for (i in 9..14) modules[8 * size + (14 - i)] = ((bits ushr i) and 1) != 0

        // Second copy along top-right and bottom-left finders
        for (i in 0..7) modules[8 * size + (size - 1 - i)] = ((bits ushr i) and 1) != 0
        for (i in 8..14) modules[(size - 15 + i) * size + 8] = ((bits ushr i) and 1) != 0
        modules[(size - 8) * size + 8] = true // Fixed dark module
    }

    private fun computeVersionBits(version: Int): Int {
        var rem = version
        repeat(12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        return (version shl 12) or rem
    }

    private fun computePenaltyScore(modules: BooleanArray, size: Int): Int {
        var penalty = 0

        // Rule 1: Runs of 5+ same-color modules in rows & columns
        for (y in 0 until size) {
            var runColor = modules[y * size]
            var runLen = 1
            for (x in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        for (x in 0 until size) {
            var runColor = modules[x]
            var runLen = 1
            for (y in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }

        // Rule 2: 2x2 blocks of same color
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val c = modules[y * size + x]
                if (c == modules[y * size + x + 1] &&
                    c == modules[(y + 1) * size + x] &&
                    c == modules[(y + 1) * size + x + 1]
                ) {
                    penalty += 3
                }
            }
        }

        // Rule 4: Dark/light balance
        var darkCount = 0
        for (m in modules) if (m) darkCount++
        val total = size * size
        val k = (kotlin.math.abs(darkCount * 20 - total * 10) + total - 1) / total - 1
        penalty += k.coerceAtLeast(0) * 10

        return penalty
    }
}
