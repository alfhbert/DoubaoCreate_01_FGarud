package com.safeguard.app.net

import android.util.Base64
import com.google.gson.Gson
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class DeviceStatus(
    val type: String = "status",
    val deviceId: String = "",
    val deviceName: String = "",
    val battery: Int = -1,
    val charging: Boolean = false,
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val accuracy: Float = 0f,
    val hasLocation: Boolean = false,
    val callState: String = "idle",
    val callNumber: String? = null,
    val callContact: String? = null,
    val scamRisk: Int = 0,
    val scamReason: String = "",
    val ts: Long = System.currentTimeMillis()
)

object PayloadCodec {
    private val gson = Gson()

    // 密钥派生要做 10,000 轮 SHA-256，每次状态发布都重算是明显的耗电点。
    // 按守护码缓存，配对码不变时只算一次。
    @Volatile
    private var cachedCode: String? = null
    @Volatile
    private var cachedKey: SecretKeySpec? = null

    fun toJson(s: DeviceStatus): String = gson.toJson(s)

    /**
     * 话题标识：由守护码单向散列得到，避免在公共 broker 上明文暴露 6 位配对码。
     * 同一守护码在任何设备上得到相同结果。
     */
    fun topicId(code: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val d = md.digest("safeguard:topic:v1:$code".toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(16)
        for (i in 0 until 8) {
            val v = d[i].toInt() and 0xFF
            if (v < 16) sb.append('0')
            sb.append(Integer.toHexString(v))
        }
        return sb.toString()
    }

    fun encrypt(plain: String, code: String): String {
        val key = deriveKey(code)
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + ct, Base64.NO_WRAP)
    }

    fun decode(b64: String, code: String): DeviceStatus? {
        return try {
            val raw = Base64.decode(b64, Base64.NO_WRAP)
            if (raw.size <= 12) {
                null
            } else {
                val iv = raw.copyOfRange(0, 12)
                val ct = raw.copyOfRange(12, raw.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, deriveKey(code), GCMParameterSpec(128, iv))
                val plain = String(cipher.doFinal(ct), Charsets.UTF_8)
                gson.fromJson(plain, DeviceStatus::class.java)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun deriveKey(code: String): SecretKeySpec {
        if (cachedCode == code) {
            cachedKey?.let { return it }
        }
        val key = computeKey(code)
        synchronized(this) {
            cachedCode = code
            cachedKey = key
        }
        return key
    }

    private fun computeKey(code: String): SecretKeySpec {
        val md = MessageDigest.getInstance("SHA-256")
        var bytes = md.digest("safeguard:v1:$code".toByteArray(Charsets.UTF_8))
        // 迭代散列（10,000 轮），提高暴力猜测 6 位守护码的成本
        repeat(10_000) {
            bytes = md.digest(bytes)
        }
        return SecretKeySpec(bytes, "AES")
    }
}
