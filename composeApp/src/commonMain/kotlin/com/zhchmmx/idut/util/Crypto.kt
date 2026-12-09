package com.zhchmmx.idut.util

/**
 * 纯 Kotlin 实现的 SHA-256 与 HMAC-SHA256。
 *
 * 原工程用 javax.crypto.Mac 做 whistle 接口签名；KMP 下 Android 可以继续用
 * JVM 实现，但 iOS 需要 CommonCrypto cinterop。为了两端行为完全一致且不引入
 * cinterop，这里统一用纯 Kotlin 实现（签名输入很短，性能完全够用）。
 */
object Sha256 {

    private val K = intArrayOf(
        0x428a2f98, 0x71374491, 0xb5c0fbcf.toInt(), 0xe9b5dba5.toInt(),
        0x3956c25b, 0x59f111f1, 0x923f82a4.toInt(), 0xab1c5ed5.toInt(),
        0xd807aa98.toInt(), 0x12835b01, 0x243185be, 0x550c7dc3,
        0x72be5d74, 0x80deb1fe.toInt(), 0x9bdc06a7.toInt(), 0xc19bf174.toInt(),
        0xe49b69c1.toInt(), 0xefbe4786.toInt(), 0x0fc19dc6, 0x240ca1cc,
        0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
        0x983e5152.toInt(), 0xa831c66d.toInt(), 0xb00327c8.toInt(), 0xbf597fc7.toInt(),
        0xc6e00bf3.toInt(), 0xd5a79147.toInt(), 0x06ca6351, 0x14292967,
        0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13,
        0x650a7354, 0x766a0abb, 0x81c2c92e.toInt(), 0x92722c85.toInt(),
        0xa2bfe8a1.toInt(), 0xa81a664b.toInt(), 0xc24b8b70.toInt(), 0xc76c51a3.toInt(),
        0xd192e819.toInt(), 0xd6990624.toInt(), 0xf40e3585.toInt(), 0x106aa070,
        0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5,
        0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
        0x748f82ee, 0x78a5636f, 0x84c87814.toInt(), 0x8cc70208.toInt(),
        0x90befffa.toInt(), 0xa4506ceb.toInt(), 0xbef9a3f7.toInt(), 0xc67178f2.toInt()
    )

    fun digest(message: ByteArray): ByteArray {
        val h = intArrayOf(
            0x6a09e667, 0xbb67ae85.toInt(), 0x3c6ef372, 0xa54ff53a.toInt(),
            0x510e527f, 0x9b05688c.toInt(), 0x1f83d9ab, 0x5be0cd19
        )

        // 预填充：0x80 + 0x00... + 64 位大端消息长度
        val bitLen = message.size.toLong() * 8
        val padded = ArrayList<Byte>(message.size + 72)
        message.forEach { padded.add(it) }
        padded.add(0x80.toByte())
        while (padded.size % 64 != 56) padded.add(0)
        for (i in 7 downTo 0) padded.add(((bitLen ushr (i * 8)) and 0xff).toByte())

        val w = IntArray(64)
        var offset = 0
        while (offset < padded.size) {
            for (t in 0 until 16) {
                w[t] = ((padded[offset + t * 4].toInt() and 0xff) shl 24) or
                    ((padded[offset + t * 4 + 1].toInt() and 0xff) shl 16) or
                    ((padded[offset + t * 4 + 2].toInt() and 0xff) shl 8) or
                    (padded[offset + t * 4 + 3].toInt() and 0xff)
            }
            for (t in 16 until 64) {
                val s0 = rotr(w[t - 15], 7) xor rotr(w[t - 15], 18) xor (w[t - 15] ushr 3)
                val s1 = rotr(w[t - 2], 17) xor rotr(w[t - 2], 19) xor (w[t - 2] ushr 10)
                w[t] = w[t - 16] + s0 + w[t - 7] + s1
            }

            var a = h[0]; var b = h[1]; var c = h[2]; var d = h[3]
            var e = h[4]; var f = h[5]; var g = h[6]; var hh = h[7]

            for (t in 0 until 64) {
                val s1 = rotr(e, 6) xor rotr(e, 11) xor rotr(e, 25)
                val ch = (e and f) xor (e.inv() and g)
                val temp1 = hh + s1 + ch + K[t] + w[t]
                val s0 = rotr(a, 2) xor rotr(a, 13) xor rotr(a, 22)
                val maj = (a and b) xor (a and c) xor (b and c)
                val temp2 = s0 + maj

                hh = g; g = f; f = e; e = d + temp1
                d = c; c = b; b = a; a = temp1 + temp2
            }

            h[0] += a; h[1] += b; h[2] += c; h[3] += d
            h[4] += e; h[5] += f; h[6] += g; h[7] += hh
            offset += 64
        }

        val out = ByteArray(32)
        for (i in 0 until 8) {
            out[i * 4] = (h[i] ushr 24).toByte()
            out[i * 4 + 1] = (h[i] ushr 16).toByte()
            out[i * 4 + 2] = (h[i] ushr 8).toByte()
            out[i * 4 + 3] = h[i].toByte()
        }
        return out
    }

    private fun rotr(x: Int, n: Int): Int = (x ushr n) or (x shl (32 - n))
}

fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
    var k = key
    if (k.size > 64) k = Sha256.digest(k)
    val block = ByteArray(64)
    k.copyInto(block)
    val ipad = ByteArray(64) { (block[it].toInt() xor 0x36).toByte() }
    val opad = ByteArray(64) { (block[it].toInt() xor 0x5c).toByte() }
    val inner = Sha256.digest(ipad + data)
    return Sha256.digest(opad + inner)
}

fun hmacSha256Hex(value: String, key: String): String =
    hmacSha256(key.encodeToByteArray(), value.encodeToByteArray()).toHex()

fun ByteArray.toHex(): String {
    val digits = "0123456789abcdef"
    val sb = StringBuilder(size * 2)
    for (b in this) {
        val v = b.toInt() and 0xff
        sb.append(digits[v ushr 4]).append(digits[v and 0x0f])
    }
    return sb.toString()
}
/** 纯 Kotlin MD5（替代 java.security.MessageDigest("MD5")），双端结果一致。 */
object Md5 {
    private val S = intArrayOf(
        7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
        5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
        4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
        6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21
    )
    private val K = IntArray(64) { i ->
        val v = kotlin.math.abs(kotlin.math.sin((i + 1).toDouble())) * 4294967296.0
        v.toLong().toInt()
    }

    fun digest(message: ByteArray): ByteArray {
        val origLen = message.size
        val withOne = origLen + 1
        val paddedLen = ((withOne + 8 + 63) / 64) * 64
        val msg = ByteArray(paddedLen)
        message.copyInto(msg)
        msg[origLen] = 0x80.toByte()
        val bitLen = origLen.toLong() * 8
        for (i in 0 until 8) msg[paddedLen - 8 + i] = ((bitLen ushr (8 * i)) and 0xff).toByte()

        var a0 = 0x67452301.toInt(); var b0 = 0xefcdab89.toInt()
        var c0 = 0x98badcfe.toInt(); var d0 = 0x10325476.toInt()
        var off = 0
        while (off < paddedLen) {
            val m = IntArray(16) { i ->
                (msg[off + i * 4].toInt() and 0xff) or
                    ((msg[off + i * 4 + 1].toInt() and 0xff) shl 8) or
                    ((msg[off + i * 4 + 2].toInt() and 0xff) shl 16) or
                    ((msg[off + i * 4 + 3].toInt() and 0xff) shl 24)
            }
            var a = a0; var b = b0; var c = c0; var d = d0
            for (i in 0 until 64) {
                val f: Int; val g: Int
                when (i / 16) {
                    0 -> { f = (b and c) or (b.inv() and d); g = i }
                    1 -> { f = (d and b) or (d.inv() and c); g = (5 * i + 1) % 16 }
                    2 -> { f = b xor c xor d; g = (3 * i + 5) % 16 }
                    else -> { f = c xor (b or d.inv()); g = (7 * i) % 16 }
                }
                val tmp = d
                d = c; c = b
                val sum = a + f + K[i] + m[g]
                b += rotl(sum, S[i])
                a = tmp
            }
            a0 += a; b0 += b; c0 += c; d0 += d
            off += 64
        }
        val out = ByteArray(16)
        intArrayOf(a0, b0, c0, d0).forEachIndexed { w, v ->
            for (i in 0 until 4) out[w * 4 + i] = ((v ushr (8 * i)) and 0xff).toByte()
        }
        return out
    }

    private fun rotl(x: Int, n: Int): Int = (x shl n) or (x ushr (32 - n))
}

/**
 * 纯 Kotlin AES（仅加密）+ CFB/NoPadding 模式，替代 javax.crypto "AES/CFB/NoPadding"。
 * 支持 128/192/256 位密钥；CFB 以整块推进（输入需为 16 的倍数，调用方已补齐）。
 */
object AesCfb {
    private val SBOX = intArrayOf(
        0x63,0x7c,0x77,0x7b,0xf2,0x6b,0x6f,0xc5,0x30,0x01,0x67,0x2b,0xfe,0xd7,0xab,0x76,
        0xca,0x82,0xc9,0x7d,0xfa,0x59,0x47,0xf0,0xad,0xd4,0xa2,0xaf,0x9c,0xa4,0x72,0xc0,
        0xb7,0xfd,0x93,0x26,0x36,0x3f,0xf7,0xcc,0x34,0xa5,0xe5,0xf1,0x71,0xd8,0x31,0x15,
        0x04,0xc7,0x23,0xc3,0x18,0x96,0x05,0x9a,0x07,0x12,0x80,0xe2,0xeb,0x27,0xb2,0x75,
        0x09,0x83,0x2c,0x1a,0x1b,0x6e,0x5a,0xa0,0x52,0x3b,0xd6,0xb3,0x29,0xe3,0x2f,0x84,
        0x53,0xd1,0x00,0xed,0x20,0xfc,0xb1,0x5b,0x6a,0xcb,0xbe,0x39,0x4a,0x4c,0x58,0xcf,
        0xd0,0xef,0xaa,0xfb,0x43,0x4d,0x33,0x85,0x45,0xf9,0x02,0x7f,0x50,0x3c,0x9f,0xa8,
        0x51,0xa3,0x40,0x8f,0x92,0x9d,0x38,0xf5,0xbc,0xb6,0xda,0x21,0x10,0xff,0xf3,0xd2,
        0xcd,0x0c,0x13,0xec,0x5f,0x97,0x44,0x17,0xc4,0xa7,0x7e,0x3d,0x64,0x5d,0x19,0x73,
        0x60,0x81,0x4f,0xdc,0x22,0x2a,0x90,0x88,0x46,0xee,0xb8,0x14,0xde,0x5e,0x0b,0xdb,
        0xe0,0x32,0x3a,0x0a,0x49,0x06,0x24,0x5c,0xc2,0xd3,0xac,0x62,0x91,0x95,0xe4,0x79,
        0xe7,0xc8,0x37,0x6d,0x8d,0xd5,0x4e,0xa9,0x6c,0x56,0xf4,0xea,0x65,0x7a,0xae,0x08,
        0xba,0x78,0x25,0x2e,0x1c,0xa6,0xb4,0xc6,0xe8,0xdd,0x74,0x1f,0x4b,0xbd,0x8b,0x8a,
        0x70,0x3e,0xb5,0x66,0x48,0x03,0xf6,0x0e,0x61,0x35,0x57,0xb9,0x86,0xc1,0x1d,0x9e,
        0xe1,0xf8,0x98,0x11,0x69,0xd9,0x8e,0x94,0x9b,0x1e,0x87,0xe9,0xce,0x55,0x28,0xdf,
        0x8c,0xa1,0x89,0x0d,0xbf,0xe6,0x42,0x68,0x41,0x99,0x2d,0x0f,0xb0,0x54,0xbb,0x16
    )
    private val RCON = intArrayOf(0x01,0x02,0x04,0x08,0x10,0x20,0x40,0x80,0x1b,0x36,0x6c,0xd8,0xab,0x4d)

    private fun xtime(x: Int): Int = ((x shl 1) xor (if (x and 0x80 != 0) 0x1b else 0)) and 0xff

    private fun expandKey(key: ByteArray): IntArray {
        val nk = key.size / 4
        val nr = nk + 6
        val w = IntArray(4 * (nr + 1))
        for (i in 0 until nk) {
            w[i] = ((key[4*i].toInt() and 0xff) shl 24) or ((key[4*i+1].toInt() and 0xff) shl 16) or
                ((key[4*i+2].toInt() and 0xff) shl 8) or (key[4*i+3].toInt() and 0xff)
        }
        for (i in nk until w.size) {
            var temp = w[i-1]
            if (i % nk == 0) {
                temp = ((temp shl 8) or (temp ushr 24))
                temp = (SBOX[(temp ushr 24) and 0xff] shl 24) or (SBOX[(temp ushr 16) and 0xff] shl 16) or
                    (SBOX[(temp ushr 8) and 0xff] shl 8) or SBOX[temp and 0xff]
                temp = temp xor (RCON[i/nk - 1] shl 24)
            } else if (nk > 6 && i % nk == 4) {
                temp = (SBOX[(temp ushr 24) and 0xff] shl 24) or (SBOX[(temp ushr 16) and 0xff] shl 16) or
                    (SBOX[(temp ushr 8) and 0xff] shl 8) or SBOX[temp and 0xff]
            }
            w[i] = w[i-nk] xor temp
        }
        return w
    }

    private fun encryptBlock(w: IntArray, nr: Int, input: ByteArray, inOff: Int, out: ByteArray, outOff: Int) {
        val s = IntArray(16)
        for (c in 0 until 4) for (r in 0 until 4) s[r*4+c] = input[inOff + 4*c + r].toInt() and 0xff
        fun addRoundKey(round: Int) {
            for (c in 0 until 4) {
                val word = w[round*4+c]
                for (r in 0 until 4) s[r*4+c] = s[r*4+c] xor ((word ushr (24 - 8*r)) and 0xff)
            }
        }
        addRoundKey(0)
        for (round in 1 until nr) {
            for (i in 0 until 16) s[i] = SBOX[s[i]]
            // ShiftRows (state stored row-major: s[r*4+c])
            for (r in 1 until 4) {
                val row = IntArray(4) { c -> s[r*4+c] }
                for (c in 0 until 4) s[r*4+c] = row[(c+r)%4]
            }
            // MixColumns
            for (c in 0 until 4) {
                val a0=s[c]; val a1=s[4+c]; val a2=s[8+c]; val a3=s[12+c]
                s[c]    = xtime(a0) xor (xtime(a1) xor a1) xor a2 xor a3
                s[4+c]  = a0 xor xtime(a1) xor (xtime(a2) xor a2) xor a3
                s[8+c]  = a0 xor a1 xor xtime(a2) xor (xtime(a3) xor a3)
                s[12+c] = (xtime(a0) xor a0) xor a1 xor a2 xor xtime(a3)
            }
            addRoundKey(round)
        }
        for (i in 0 until 16) s[i] = SBOX[s[i]]
        for (r in 1 until 4) {
            val row = IntArray(4) { c -> s[r*4+c] }
            for (c in 0 until 4) s[r*4+c] = row[(c+r)%4]
        }
        addRoundKey(nr)
        for (c in 0 until 4) for (r in 0 until 4) out[outOff + 4*c + r] = s[r*4+c].toByte()
    }

    /** AES-CFB 加密（NoPadding，整块）。key/iv 长度需合法（iv=16）。 */
    fun encrypt(key: ByteArray, iv: ByteArray, data: ByteArray): ByteArray {
        require(data.size % 16 == 0) { "CFB NoPadding requires multiple of 16" }
        val nk = key.size / 4
        val nr = nk + 6
        val w = expandKey(key)
        val out = ByteArray(data.size)
        var feedback = iv.copyOf()
        var off = 0
        while (off < data.size) {
            val encrypted = ByteArray(16)
            encryptBlock(w, nr, feedback, 0, encrypted, 0)
            for (i in 0 until 16) {
                out[off+i] = (data[off+i].toInt() xor encrypted[i].toInt()).toByte()
                feedback[i] = out[off+i]
            }
            off += 16
        }
        return out
    }
}
