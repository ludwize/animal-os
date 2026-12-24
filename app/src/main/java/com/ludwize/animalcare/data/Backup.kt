package com.ludwize.animalcare.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup = one zip (data.json + photos/ + files/) written through the Storage Access Framework.
 * The user picks the file once in the system picker (e.g. Google Drive), we keep a persistable
 * permission and overwrite it on every backup. No Google sign-in / OAuth needed.
 */
object Backup {
    const val FILE_NAME = "Sharo-backup.zip"
    private const val WORK = "auto-backup"

    fun takePermission(ctx: Context, uri: Uri) {
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        Prefs.backupUri = uri.toString()
        Prefs.backupName = MediaFiles.displayName(ctx, uri) ?: FILE_NAME
    }

    /**
     * Installs set up before the rename still write to the file chosen then ("AnimalOS-backup.zip").
     * Rename it in place to "Sharo-…" when the storage provider allows it (Drive and local storage do);
     * otherwise keep writing to the old file, and "Change location" picks a new one. Restore accepts any name.
     */
    fun renameLegacyFile(ctx: Context) {
        val old = Prefs.backupName ?: return
        if (!old.startsWith("AnimalOS", ignoreCase = true) && !old.startsWith("Animal OS", ignoreCase = true)) return
        val uri = Prefs.backupUri?.let(Uri::parse) ?: return
        val newName = "Sharo" + old.substring(if (old[6] == ' ') 9 else 8)
        runCatching {
            val renamed = DocumentsContract.renameDocument(ctx.contentResolver, uri, newName) ?: uri
            if (renamed != uri) {
                runCatching { ctx.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
                takePermission(ctx, renamed)
            } else {
                Prefs.backupName = MediaFiles.displayName(ctx, uri) ?: newName
            }
            Log.i(TAG, "backup file renamed: $old -> ${Prefs.backupName}")
        }.onFailure { Log.w(TAG, "backup file rename not possible: ${it.message}") }
    }

    suspend fun backupNow(ctx: Context): Result<Long> = withContext(Dispatchers.IO) {
        renameLegacyFile(ctx)
        val target = Prefs.backupUri ?: return@withContext Result.failure(IllegalStateException(tr("Nije izabrano mesto za rezervnu kopiju", "No backup location chosen", "No se ha elegido dónde guardar la copia", "Nessuna posizione scelta per il backup", "Aucun emplacement de sauvegarde choisi")))
        runCatching {
            Store.flushBlocking()
            var bytes = 0L
            ctx.contentResolver.openOutputStream(Uri.parse(target), "wt")!!.use { os ->
                val counting = object : java.io.FilterOutputStream(os) {
                    override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len); bytes += len }
                    override fun write(b: Int) { out.write(b); bytes++ }
                }
                ZipOutputStream(counting).use { zip ->
                    zip.putNextEntry(ZipEntry("data.json"))
                    zip.write(JsonFmt.encodeToString(Db.serializer(), Store.db.value).toByteArray())
                    zip.closeEntry()
                    addDir(zip, Store.photosDir, "photos/")
                    addDir(zip, Store.filesDir, "files/")
                }
            }
            Prefs.lastBackupAt = System.currentTimeMillis()
            Prefs.lastBackupError = null
            bytes
        }.onFailure {
            Log.e(TAG, "backup failed", it)
            Prefs.lastBackupError = it.message ?: it.javaClass.simpleName
        }
    }

    private fun addDir(zip: ZipOutputStream, dir: File, prefix: String) {
        dir.listFiles()?.filter { it.isFile }?.forEach { f ->
            zip.putNextEntry(ZipEntry(prefix + f.name))
            f.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }

    /** Restores from a backup zip. Validates data.json before touching anything. */
    suspend fun restore(ctx: Context, uri: Uri): Result<Db> = withContext(Dispatchers.IO) {
        runCatching {
            val staging = File(ctx.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
            ctx.contentResolver.openInputStream(uri)!!.use { inp ->
                ZipInputStream(inp).use { zip ->
                    while (true) {
                        val e = zip.nextEntry ?: break
                        val name = e.name
                        if (e.isDirectory || name.contains("..")) continue
                        val out = File(staging, name)
                        out.parentFile?.mkdirs()
                        out.outputStream().use { zip.copyTo(it) }
                    }
                }
            }
            val db = Store.readFile(File(staging, "data.json")) ?: error(tr("U fajlu nema ispravne baze (data.json)", "The file has no valid data (data.json)", "El archivo no contiene datos válidos (data.json)", "Il file non contiene dati validi (data.json)", "Le fichier ne contient pas de données valides (data.json)"))
            Store.photosDir.listFiles()?.forEach { it.delete() }
            Store.filesDir.listFiles()?.forEach { it.delete() }
            File(staging, "photos").listFiles()?.forEach { it.copyTo(File(Store.photosDir, it.name), overwrite = true) }
            File(staging, "files").listFiles()?.forEach { it.copyTo(File(Store.filesDir, it.name), overwrite = true) }
            staging.deleteRecursively()
            Store.replace(db)
            db
        }.onFailure { Log.e(TAG, "restore failed", it) }
    }

    fun schedule(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        if (Prefs.autoBackup && Prefs.backupUri != null) {
            wm.enqueueUniquePeriodicWork(
                WORK, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<BackupWorker>(12, TimeUnit.HOURS).build(),
            )
        } else wm.cancelUniqueWork(WORK)
    }
}

class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        if (Prefs.backupUri == null || !Prefs.autoBackup) return Result.success()
        if (Prefs.lastChangeAt <= Prefs.lastBackupAt) return Result.success()
        return if (Backup.backupNow(applicationContext).isSuccess) Result.success() else Result.retry()
    }
}
