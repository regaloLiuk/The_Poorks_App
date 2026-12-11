package com.rankly.app.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Gestione delle immagini scelte dall'utente (avatar e logo del gruppo).
 *
 * Le immagini vengono importate come miniature JPEG quadrate codificate in data URI:
 * - restano leggibili dopo il riavvio (non dipendono dai permessi temporanei sugli URI);
 * - possono essere salvate su Supabase e quindi viste da tutti i membri del gruppo.
 */
object ImageCodec {
    const val AVATAR_SIZE_PX = 192
    const val LOGO_SIZE_PX = 256

    private const val DATA_URI_PREFIX = "data:image/jpeg;base64,"
    private const val JPEG_QUALITY = 82
    private const val BACKGROUND_ARGB = 0xFF071949.toInt()

    // Cache delle bitmap decodificate: evita di ridecodificare avatar e loghi a ogni ricomposizione.
    private val cache = LruCache<String, ImageBitmap>(48)

    /**
     * Importa l'immagine [uri] scelta dal selettore di sistema e la restituisce come data URI
     * quadrato di [sizePx] lato, con orientamento EXIF applicato. Da chiamare fuori dal main thread.
     */
    suspend fun importAsDataUri(context: Context, uri: Uri, sizePx: Int): String = withContext(Dispatchers.IO) {
        val source = decodeSampled(sizePx * 2) { context.contentResolver.openInputStream(uri) }
            ?: throw IllegalArgumentException("Impossibile leggere l'immagine selezionata.")
        val rotation = readExifRotation(context, uri)
        val output = renderSquare(source, sizePx, rotation)
        val bytes = ByteArrayOutputStream().use { stream ->
            output.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
            stream.toByteArray()
        }
        DATA_URI_PREFIX + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    /** Bitmap già presente in cache per [source] alla dimensione richiesta, se disponibile. */
    fun cached(source: String, sizePx: Int): ImageBitmap? = cache.get(cacheKey(source, sizePx))

    /**
     * Decodifica (in modo campionato) un data URI, un URI `content://` o `file://`.
     * Restituisce null se l'immagine non è più disponibile (es. vecchi URI locali v1).
     */
    fun decode(context: Context, source: String, sizePx: Int): ImageBitmap? {
        if (source.isBlank()) return null
        val key = cacheKey(source, sizePx)
        cache.get(key)?.let { return it }
        val bitmap = runCatching {
            if (source.startsWith("data:")) {
                val bytes = Base64.decode(source.substringAfter("base64,", ""), Base64.DEFAULT)
                decodeSampled(sizePx) { bytes.inputStream() }
            } else {
                decodeSampled(sizePx) { context.contentResolver.openInputStream(Uri.parse(source)) }
            }
        }.getOrNull() ?: return null
        return bitmap.asImageBitmap().also { cache.put(key, it) }
    }

    private fun cacheKey(source: String, sizePx: Int): String =
        "${source.length}:${source.hashCode()}:$sizePx"

    /**
     * Doppia lettura: prima solo le dimensioni, poi la decodifica con `inSampleSize`
     * per non caricare in memoria foto da decine di megapixel.
     */
    private fun decodeSampled(targetPx: Int, openStream: () -> java.io.InputStream?): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= targetPx && bounds.outHeight / (sampleSize * 2) >= targetPx) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return openStream()?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    /** Ritaglio centrale quadrato, rotazione EXIF e sfondo navy per le immagini trasparenti. */
    private fun renderSquare(source: Bitmap, sizePx: Int, rotation: Int): Bitmap {
        val side = minOf(source.width, source.height)
        val left = (source.width - side) / 2
        val top = (source.height - side) / 2
        val matrix = Matrix().apply { if (rotation != 0) postRotate(rotation.toFloat()) }
        val cropped = Bitmap.createBitmap(source, left, top, side, side, matrix, true)
        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        Canvas(output).apply {
            drawColor(BACKGROUND_ARGB)
            drawBitmap(cropped, null, Rect(0, 0, sizePx, sizePx), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        }
        return output
    }

    private fun readExifRotation(context: Context, uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    }.getOrDefault(0)
}
