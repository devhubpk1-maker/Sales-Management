package com.example.data.security

import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Pure Kotlin RFC 7914 scrypt implementation matching @noble/hashes & desktop Deal Heaven v2:
 * Format: "scrypt$<salt>$<hash>"
 * Parameters: N = 16384, r = 8, p = 1, dkLen = 32
 * Both pin and salt are encoded directly as UTF-8 bytes (salt is the 32-char hex text itself).
 */
object PinHasher {
  const val SCRYPT_N = 16384
  const val SCRYPT_R = 8
  const val SCRYPT_P = 1
  const val SCRYPT_DK_LEN = 32

  private val secureRandom = SecureRandom()

  fun isValidPinFormat(pin: String): Boolean =
    pin.length in 4..8 && pin.all { it in '0'..'9' }

  fun generateSaltHex(numBytes: Int = 16): String {
    val bytes = ByteArray(numBytes)
    secureRandom.nextBytes(bytes)
    return bytes.toHexLower()
  }

  fun hashPin(pin: String, salt: String = generateSaltHex()): String {
    val dk =
      scrypt(
        password = pin.toByteArray(Charsets.UTF_8),
        salt = salt.toByteArray(Charsets.UTF_8),
        n = SCRYPT_N,
        r = SCRYPT_R,
        p = SCRYPT_P,
        dkLen = SCRYPT_DK_LEN,
      )
    return "scrypt$$salt$${dk.toHexLower()}"
  }

  fun verifyPin(pin: String, storedHash: String?): Boolean {
    if (storedHash.isNullOrBlank()) return false
    val parts = storedHash.split('$')
    if (parts.size != 3 || parts[0] != "scrypt") return false
    val salt = parts[1]
    val expectedHex = parts[2].lowercase()
    if (salt.isEmpty() || expectedHex.isEmpty()) return false

    val derived =
      scrypt(
        password = pin.toByteArray(Charsets.UTF_8),
        salt = salt.toByteArray(Charsets.UTF_8),
        n = SCRYPT_N,
        r = SCRYPT_R,
        p = SCRYPT_P,
        dkLen = SCRYPT_DK_LEN,
      )
    val actualHex = derived.toHexLower()
    return constantTimeEquals(actualHex.toByteArray(Charsets.UTF_8), expectedHex.toByteArray(Charsets.UTF_8))
  }

  fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
    var diff = a.size xor b.size
    val maxLen = maxOf(a.size, b.size)
    for (i in 0 until maxLen) {
      val byteA = if (i < a.size) a[i].toInt() and 0xFF else 0
      val byteB = if (i < b.size) b[i].toInt() and 0xFF else 0
      diff = diff or (byteA xor byteB)
    }
    return diff == 0
  }

  fun scrypt(
    password: ByteArray,
    salt: ByteArray,
    n: Int,
    r: Int,
    p: Int,
    dkLen: Int,
  ): ByteArray {
    require(n > 1 && (n and (n - 1)) == 0) { "N must be a power of 2 > 1" }
    require(r > 0 && p > 0 && dkLen > 0) { "Invalid scrypt parameters" }

    val blockBytes = 128 * r
    val bBytes = pbkdf2HmacSha256(password, salt, p * blockBytes)
    val blockInts = 32 * r
    val v = IntArray(n * blockInts)
    val xy = IntArray(2 * blockInts)

    for (i in 0 until p) {
      val offsetBytes = i * blockBytes
      val blockStart = i * blockInts
      // Unpack little-endian 32-bit integers into xy[0 .. blockInts-1]
      for (k in 0 until blockInts) {
        val bi = offsetBytes + k * 4
        xy[k] =
          (bBytes[bi].toInt() and 0xFF) or
          ((bBytes[bi + 1].toInt() and 0xFF) shl 8) or
          ((bBytes[bi + 2].toInt() and 0xFF) shl 16) or
          ((bBytes[bi + 3].toInt() and 0xFF) shl 24)
      }

      scryptROMix(xy, v, r, n, blockInts)

      // Repack little-endian integers back to bBytes
      for (k in 0 until blockInts) {
        val vInt = xy[k]
        val bi = offsetBytes + k * 4
        bBytes[bi] = (vInt and 0xFF).toByte()
        bBytes[bi + 1] = ((vInt ushr 8) and 0xFF).toByte()
        bBytes[bi + 2] = ((vInt ushr 16) and 0xFF).toByte()
        bBytes[bi + 3] = ((vInt ushr 24) and 0xFF).toByte()
      }
      // Keep blockStart unused check happy — multi-p operates in-place in bBytes
      @Suppress("UNUSED_VARIABLE")
      val unused = blockStart
    }

    return pbkdf2HmacSha256(password, bBytes, dkLen)
  }

  private fun scryptROMix(
    xy: IntArray,
    v: IntArray,
    r: Int,
    n: Int,
    blockInts: Int,
  ) {
    // xy[0 .. blockInts-1] = X, xy[blockInts .. 2*blockInts-1] = scratch Y
    for (i in 0 until n) {
      System.arraycopy(xy, 0, v, i * blockInts, blockInts)
      blockMix(xy, 0, blockInts, r)
      System.arraycopy(xy, blockInts, xy, 0, blockInts)
    }

    val mask = n - 1
    val lastSubBlockOffset = (2 * r - 1) * 16
    for (i in 0 until n) {
      val j = xy[lastSubBlockOffset] and mask
      val vOffset = j * blockInts
      for (k in 0 until blockInts) {
        xy[k] = xy[k] xor v[vOffset + k]
      }
      blockMix(xy, 0, blockInts, r)
      System.arraycopy(xy, blockInts, xy, 0, blockInts)
    }
  }

  private fun blockMix(
    buf: IntArray,
    srcOffset: Int,
    dstOffset: Int,
    r: Int,
  ) {
    val x = IntArray(16)
    System.arraycopy(buf, srcOffset + (2 * r - 1) * 16, x, 0, 16)
    val salsaScratch = IntArray(16)

    for (i in 0 until 2 * r) {
      val bOff = srcOffset + i * 16
      for (k in 0 until 16) {
        x[k] = x[k] xor buf[bOff + k]
      }
      salsa208Core(x, salsaScratch)
      val targetSubBlock = if ((i and 1) == 0) i ushr 1 else r + (i ushr 1)
      System.arraycopy(x, 0, buf, dstOffset + targetSubBlock * 16, 16)
    }
  }

  private fun salsa208Core(b: IntArray, x: IntArray) {
    System.arraycopy(b, 0, x, 0, 16)
    for (round in 0 until 4) {
      x[4] = x[4] xor rotl(x[0] + x[12], 7)
      x[8] = x[8] xor rotl(x[4] + x[0], 9)
      x[12] = x[12] xor rotl(x[8] + x[4], 13)
      x[0] = x[0] xor rotl(x[12] + x[8], 18)

      x[9] = x[9] xor rotl(x[5] + x[1], 7)
      x[13] = x[13] xor rotl(x[9] + x[5], 9)
      x[1] = x[1] xor rotl(x[13] + x[9], 13)
      x[5] = x[5] xor rotl(x[1] + x[13], 18)

      x[14] = x[14] xor rotl(x[10] + x[6], 7)
      x[2] = x[2] xor rotl(x[14] + x[10], 9)
      x[6] = x[6] xor rotl(x[2] + x[14], 13)
      x[10] = x[10] xor rotl(x[6] + x[2], 18)

      x[3] = x[3] xor rotl(x[15] + x[11], 7)
      x[7] = x[7] xor rotl(x[3] + x[15], 9)
      x[11] = x[11] xor rotl(x[7] + x[3], 13)
      x[15] = x[15] xor rotl(x[11] + x[ 7], 18)

      x[1] = x[1] xor rotl(x[0] + x[3], 7)
      x[2] = x[2] xor rotl(x[1] + x[0], 9)
      x[3] = x[3] xor rotl(x[2] + x[1], 13)
      x[0] = x[0] xor rotl(x[3] + x[2], 18)

      x[6] = x[6] xor rotl(x[5] + x[4], 7)
      x[7] = x[7] xor rotl(x[6] + x[5], 9)
      x[4] = x[4] xor rotl(x[7] + x[6], 13)
      x[5] = x[5] xor rotl(x[4] + x[7], 18)

      x[11] = x[11] xor rotl(x[10] + x[9], 7)
      x[8] = x[8] xor rotl(x[11] + x[10], 9)
      x[9] = x[9] xor rotl(x[8] + x[11], 13)
      x[10] = x[10] xor rotl(x[9] + x[8], 18)

      x[12] = x[12] xor rotl(x[15] + x[14], 7)
      x[13] = x[13] xor rotl(x[12] + x[15], 9)
      x[14] = x[14] xor rotl(x[13] + x[12], 13)
      x[15] = x[15] xor rotl(x[14] + x[13], 18)
    }
    for (i in 0 until 16) {
      b[i] += x[i]
    }
  }

  private fun rotl(v: Int, c: Int): Int = (v shl c) or (v ushr (32 - c))

  private fun pbkdf2HmacSha256(
    password: ByteArray,
    salt: ByteArray,
    dkLen: Int,
  ): ByteArray {
    // Java's SecretKeySpec rejects empty byte[]; for HMAC-SHA256 an all-zero key produces identical key schedule.
    val keyBytes = if (password.isEmpty()) ByteArray(1) else password
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(keyBytes, "HmacSHA256"))

    val hashLen = 32
    val blocks = (dkLen + hashLen - 1) / hashLen
    val out = ByteArray(blocks * hashLen)
    val blockInput = ByteArray(salt.size + 4)
    System.arraycopy(salt, 0, blockInput, 0, salt.size)

    for (blockIndex in 1..blocks) {
      blockInput[salt.size] = ((blockIndex ushr 24) and 0xFF).toByte()
      blockInput[salt.size + 1] = ((blockIndex ushr 16) and 0xFF).toByte()
      blockInput[salt.size + 2] = ((blockIndex ushr 8) and 0xFF).toByte()
      blockInput[salt.size + 3] = (blockIndex and 0xFF).toByte()
      val u1 = mac.doFinal(blockInput)
      System.arraycopy(u1, 0, out, (blockIndex - 1) * hashLen, hashLen)
    }

    return out.copyOf(dkLen)
  }

  fun ByteArray.toHexLower(): String {
    val chars = CharArray(size * 2)
    val hex = "0123456789abcdef"
    for (i in indices) {
      val v = this[i].toInt() and 0xFF
      chars[i * 2] = hex[v ushr 4]
      chars[i * 2 + 1] = hex[v and 0x0F]
    }
    return String(chars)
  }
}
