package com.example.engine

/**
 * Compact pure-Kotlin offline QR Code generator (Byte mode, ECC Level L, Versions 1..6).
 * Generates scannable QR matrices entirely on-device with zero network requests.
 */
object QrCodeGenerator {

    private val EXP = IntArray(512)
    private val LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            EXP[i] = x
            LOG[x] = i
            x = x shl 1
            if (x >= 256) x = x xor 0x11D
        }
        for (i in 255 until 512) EXP[i] = EXP[i - 255]
    }

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val ecCodewords: Int,
        val alignment: IntArray
    )

    // Single-block ECC-L specs (ISO/IEC 18004)
    private val SPECS = listOf(
        VersionSpec(1, 21, 19, 7, intArrayOf()),
        VersionSpec(2, 25, 34, 10, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, intArrayOf(6, 26)),
        VersionSpec(5, 37, 108, 26, intArrayOf(6, 30)),
        VersionSpec(6, 41, 136, 18, intArrayOf(6, 34)) // v6-L has 2 blocks of (68 data, 18 ec)
    )

    fun encode(text: String): Array<BooleanArray>? {
        val raw = text.toByteArray(Charsets.UTF_8)
        val payload = if (raw.size > 134) raw.copyOf(134) else raw
        val spec = SPECS.firstOrNull { payload.size + 2 <= it.dataCodewords } ?: return null

        val data = buildDataCodewords(payload, spec.dataCodewords)
        val interleaved = if (spec.version == 6) {
            val b1 = data.copyOfRange(0, 68)
            val b2 = data.copyOfRange(68, 136)
            val e1 = reedSolomon(b1, 18)
            val e2 = reedSolomon(b2, 18)
            val out = IntArray(b1.size + b2.size + e1.size + e2.size)
            var idx = 0
            for (i in 0 until 68) {
                out[idx++] = b1[i]
                out[idx++] = b2[i]
            }
            for (i in 0 until 18) {
                out[idx++] = e1[i]
                out[idx++] = e2[i]
            }
            out
        } else {
            val ec = reedSolomon(data, spec.ecCodewords)
            IntArray(data.size + ec.size) { i -> if (i < data.size) data[i] else ec[i - data.size] }
        }

        val n = spec.size
        val modules = Array(n) { BooleanArray(n) }
        val isFunc = Array(n) { BooleanArray(n) }

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                modules[r][c] = dark
                isFunc[r][c] = true
            }
        }

        // Finder patterns + separators
        fun placeFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    val inBox = dr in 0..6 && dc in 0..6
                    val dark = inBox && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 ||
                            (dr in 2..4 && dc in 2..4)
                        )
                    setFunc(r, c, dark)
                }
            }
        }
        placeFinder(0, 0)
        placeFinder(0, n - 7)
        placeFinder(n - 7, 0)

        // Timing patterns
        for (i in 8 until n - 8) {
            setFunc(6, i, i % 2 == 0)
            setFunc(i, 6, i % 2 == 0)
        }

        // Alignment patterns
        if (spec.alignment.isNotEmpty()) {
            for (ar in spec.alignment) {
                for (ac in spec.alignment) {
                    if (isFunc[ar][ac]) continue
                    for (dr in -2..2) {
                        for (dc in -2..2) {
                            val dark = kotlin.math.abs(dr) == 2 || kotlin.math.abs(dc) == 2 || (dr == 0 && dc == 0)
                            setFunc(ar + dr, ac + dc, dark)
                        }
                    }
                }
            }
        }

        // Dark module
        setFunc(4 * spec.version + 9, 8, true)

        // Reserve format info areas
        for (i in 0..8) {
            if (!isFunc[8][i]) setFunc(8, i, false)
            if (!isFunc[i][8]) setFunc(i, 8, false)
        }
        for (i in n - 8 until n) {
            if (!isFunc[8][i]) setFunc(8, i, false)
        }
        for (i in n - 7 until n) {
            if (!isFunc[i][8]) setFunc(i, 8, false)
        }

        // Place data bits (zigzag) + mask 0: (r + c) % 2 == 0
        val totalBits = interleaved.size * 8
        var bitIdx = 0
        var col = n - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            val rows = if (upward) (n - 1 downTo 0) else (0 until n)
            for (r in rows) {
                for (offset in 0..1) {
                    val c = col - offset
                    if (!isFunc[r][c]) {
                        val bit = if (bitIdx < totalBits) {
                            ((interleaved[bitIdx / 8] ushr (7 - (bitIdx % 8))) and 1) == 1
                        } else {
                            false
                        }
                        val masked = if ((r + c) % 2 == 0) !bit else bit
                        modules[r][c] = masked
                        bitIdx++
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Format info for ECC Level L (01) + Mask 0 (000) -> BCH + XOR 0x5412 = 0x77C4
        val formatBits = 0x77C4
        for (i in 0 until 15) {
            val bit = ((formatBits ushr i) and 1) == 1
            // Copy 1 (top-left)
            when {
                i < 6 -> modules[8][i] = bit
                i == 6 -> modules[8][7] = bit
                i == 7 -> modules[8][8] = bit
                i == 8 -> modules[7][8] = bit
                else -> modules[14 - i][8] = bit
            }
            // Copy 2 (split bottom-left & top-right)
            if (i < 8) {
                modules[n - 1 - i][8] = bit
            } else {
                modules[8][n - 15 + i] = bit
            }
        }

        return modules
    }

    private fun buildDataCodewords(bytes: ByteArray, capacity: Int): IntArray {
        val bits = ArrayList<Int>(capacity * 8)
        fun append(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value ushr i) and 1)
        }
        append(0b0100, 4) // Byte mode
        append(bytes.size, 8)
        for (b in bytes) append(b.toInt() and 0xFF, 8)
        // Terminator
        val remaining = capacity * 8 - bits.size
        append(0, remaining.coerceIn(0, 4))
        while (bits.size % 8 != 0) bits.add(0)

        val out = IntArray(capacity)
        var i = 0
        while (i * 8 < bits.size && i < capacity) {
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or bits[i * 8 + b]
            out[i] = v
            i++
        }
        val pads = intArrayOf(0xEC, 0x11)
        var p = 0
        while (i < capacity) {
            out[i++] = pads[p % 2]
            p++
        }
        return out
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return EXP[LOG[a] + LOG[b]]
    }

    private fun reedSolomon(data: IntArray, ecLen: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until ecLen) {
            val next = IntArray(gen.size + 1)
            val root = EXP[i]
            for (j in gen.indices) {
                next[j] = next[j] xor gfMul(gen[j], 1)
                next[j + 1] = next[j + 1] xor gfMul(gen[j], root)
            }
            gen = next
        }
        val rem = IntArray(ecLen)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecLen - 1)
            rem[ecLen - 1] = 0
            if (factor != 0) {
                for (j in 0 until ecLen) {
                    rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
                }
            }
        }
        return rem
    }
}
