package com.olive.diary.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores inserted page images strictly offline in app-private storage.
 * Standard diary images live in `filesDir/olive_media`; Secret Page images are
 * AES-256-GCM encrypted at rest in `filesDir/olive_secret_media`.
 */
class MediaStorage(private val context: Context) {

    private val mediaDir: File
        get() = File(context.filesDir, "olive_media").apply { mkdirs() }

    private val secretMediaDir: File
        get() = File(context.filesDir, "olive_secret_media").apply { mkdirs() }

    /** Imports and downscales (if huge) a user-picked image into local offline storage. */
    fun importImage(uri: Uri, encryptedForSecretProfileId: Long? = null): String {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read selected image.")
        val normalizedBytes = normalizeImageBytes(rawBytes)

        val fileName = "${UUID.randomUUID()}.jpg"
        if (encryptedForSecretProfileId != null) {
            val encrypted = encryptMediaBytes(encryptedForSecretProfileId, normalizedBytes)
            File(secretMediaDir, "$fileName.enc").writeBytes(encrypted)
        } else {
            File(mediaDir, fileName).writeBytes(normalizedBytes)
        }
        return fileName
    }

    fun loadBitmap(fileName: String, encryptedForSecretProfileId: Long? = null): Bitmap? {
        val bytes = if (encryptedForSecretProfileId != null) {
            val file = File(secretMediaDir, "$fileName.enc")
            if (!file.exists()) return null
            runCatching { decryptMediaBytes(encryptedForSecretProfileId, file.readBytes()) }.getOrNull()
                ?: return null
        } else {
            val file = File(mediaDir, fileName)
            if (!file.exists()) return null
            file.readBytes()
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        return applyExifOrientation(bytes, decoded)
    }

    fun deleteImage(fileName: String, isSecret: Boolean = false) {
        val file = if (isSecret) {
            File(secretMediaDir, "$fileName.enc")
        } else {
            File(mediaDir, fileName)
        }
        if (file.exists()) file.delete()
    }

    fun readStandardMediaBytes(fileName: String): ByteArray? {
        val file = File(mediaDir, fileName)
        return if (file.exists()) file.readBytes() else null
    }

    fun writeStandardMediaBytes(fileName: String, bytes: ByteArray) {
        val safeName = File(fileName).name
        File(mediaDir, safeName).writeBytes(bytes)
    }

    fun clearAllStandardMedia() {
        mediaDir.listFiles()?.forEach { it.delete() }
    }

    fun deleteSecretMediaFiles(fileNames: List<String>) {
        fileNames.forEach { name -> deleteImage(name, isSecret = true) }
    }

    private fun normalizeImageBytes(rawBytes: ByteArray): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxDim <= 0) return rawBytes

        var sampleSize = 1
        while (maxDim / sampleSize > MAX_IMAGE_DIMENSION) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            ?: return rawBytes
        val oriented = applyExifOrientation(rawBytes, decoded)
        return try {
            val out = ByteArrayOutputStream()
            oriented.compress(Bitmap.CompressFormat.JPEG, 86, out)
            out.toByteArray()
        } finally {
            oriented.recycle()
        }
    }

    private fun applyExifOrientation(rawBytes: ByteArray, bitmap: Bitmap): Bitmap {
        val orientation = readExifOrientation(rawBytes)
        val transform = exifTransformForOrientation(orientation)
        if (transform.isIdentity) return bitmap

        val matrix = Matrix().apply {
            if (transform.rotationDegrees != 0f) {
                postRotate(transform.rotationDegrees)
            }
            if (transform.scaleX != 1f || transform.scaleY != 1f) {
                postScale(transform.scaleX, transform.scaleY)
            }
        }
        val transformed = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true,
        )
        if (transformed !== bitmap) {
            bitmap.recycle()
        }
        return transformed
    }

    private fun readExifOrientation(rawBytes: ByteArray): Int =
        runCatching {
            ExifInterface(ByteArrayInputStream(rawBytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun encryptMediaBytes(profileId: Long, plainBytes: ByteArray): ByteArray {
        val key = getOrCreateMediaKey(profileId)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plainBytes)
        return ByteArray(iv.size + ciphertext.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(ciphertext, 0, this, iv.size, ciphertext.size)
        }
    }

    private fun decryptMediaBytes(profileId: Long, combined: ByteArray): ByteArray {
        require(combined.size > 12)
        val iv = combined.copyOfRange(0, 12)
        val ciphertext = combined.copyOfRange(12, combined.size)
        val key = getOrCreateMediaKey(profileId)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun getOrCreateMediaKey(profileId: Long): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "olive_secret_media_$profileId"
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val MAX_IMAGE_DIMENSION = 1600
    }
}

internal data class ExifTransform(
    val rotationDegrees: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
) {
    val isIdentity: Boolean
        get() = rotationDegrees == 0f && scaleX == 1f && scaleY == 1f
}

internal fun exifTransformForOrientation(orientation: Int): ExifTransform = when (orientation) {
    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> ExifTransform(scaleX = -1f)
    ExifInterface.ORIENTATION_ROTATE_180 -> ExifTransform(rotationDegrees = 180f)
    ExifInterface.ORIENTATION_FLIP_VERTICAL -> ExifTransform(rotationDegrees = 180f, scaleX = -1f)
    ExifInterface.ORIENTATION_TRANSPOSE -> ExifTransform(rotationDegrees = 90f, scaleX = -1f)
    ExifInterface.ORIENTATION_ROTATE_90 -> ExifTransform(rotationDegrees = 90f)
    ExifInterface.ORIENTATION_TRANSVERSE -> ExifTransform(rotationDegrees = 270f, scaleX = -1f)
    ExifInterface.ORIENTATION_ROTATE_270 -> ExifTransform(rotationDegrees = 270f)
    else -> ExifTransform()
}
