package com.ludwize.animalcare.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File

/** Imports photos and documents into app storage so they survive and go into backups. */
object MediaFiles {
    private const val MAX_SIDE = 1600

    fun cameraUri(ctx: Context): Uri {
        val f = File(ctx.cacheDir, "camera").apply { mkdirs() }.let { File(it, "capture.jpg") }
        f.delete()
        return FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    }

    /** Copies + downsizes an image into photos/. Returns the stored file name. */
    fun importPhoto(ctx: Context, uri: Uri, dir: File = Store.photosDir): String? = runCatching {
        val name = "${newId()}.jpg"
        val out = File(dir, name)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_SIDE || bounds.outHeight / (sample * 2) >= MAX_SIDE) sample *= 2
        val bmp = ctx.contentResolver.openInputStream(uri)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("decode failed")
        val rotation = runCatching {
            ctx.contentResolver.openInputStream(uri)!!.use { ExifInterface(it).rotationDegrees }
        }.getOrDefault(0)
        val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(bmp.width, bmp.height))
        val m = Matrix().apply { if (rotation != 0) postRotate(rotation.toFloat()); if (scale < 1f) postScale(scale, scale) }
        val fixed = if (rotation != 0 || scale < 1f) Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true) else bmp
        out.outputStream().use { fixed.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        name
    }.onFailure { Log.e(TAG, "photo import failed", it) }.getOrNull()

    /** Imports a document (PDF or image) into files/. Images are downsized, others copied as-is. */
    fun importAttachment(ctx: Context, uri: Uri): String? {
        val mime = ctx.contentResolver.getType(uri).orEmpty()
        if (mime.startsWith("image/")) return importPhoto(ctx, uri, Store.filesDir)
        return runCatching {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: displayName(ctx, uri)?.substringAfterLast('.', "bin") ?: "bin"
            val name = "${newId()}.$ext"
            ctx.contentResolver.openInputStream(uri)!!.use { inp -> File(Store.filesDir, name).outputStream().use { inp.copyTo(it) } }
            name
        }.onFailure { Log.e(TAG, "attachment import failed", it) }.getOrNull()
    }

    fun displayName(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    fun photo(name: String) = File(Store.photosDir, name)
    fun attachment(name: String) = File(Store.filesDir, name)
    fun isImage(name: String) = name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png") || name.endsWith(".webp")

    /** Opens an attachment in an external viewer (PDF reader, gallery). */
    fun open(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension) ?: "*/*"
        runCatching {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
