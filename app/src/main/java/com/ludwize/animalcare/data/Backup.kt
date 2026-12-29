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
            // With no animals there is nothing to save, and writing would wipe a copy made earlier (new phone).
            if (Store.db.value.animals.isEmpty() && hasContent(ctx, Uri.parse(target))) {
                Prefs.dataProblem = true // automatic backup waits for a restore or a manual backup
                error(tr("Ovaj fajl već sadrži kopiju i nije prepisan. Vratite podatke: Podešavanja > Vrati iz kopije.", "This file already holds a backup and was not overwritten. Get your data back in Settings > Restore.", "Este archivo ya contiene una copia y no se ha sobrescrito. Recupera tus datos en Ajustes > Restaurar.", "Questo file contiene già un backup e non è stato sovrascritto. Recupera i dati in Impostazioni > Ripristina.", "Ce fichier contient déjà une sauvegarde et n'a pas été écrasé. Récupérez vos données dans Paramètres > Restaurer."))
            }
            // Build the whole zip first: a failure here must not touch the existing backup.
            val staged = File(ctx.cacheDir, FILE_NAME)
            staged.outputStream().use { DbFile.writeZip(it, Store.db.value, Store.photosDir, Store.filesDir) }
            val bytes = staged.length()
            ctx.contentResolver.openOutputStream(Uri.parse(target), "wt")!!.use { os -> staged.inputStream().use { it.copyTo(os) } }
            staged.delete()
            Prefs.dataProblem = false
            Prefs.lastBackupAt = System.currentTimeMillis()
            Prefs.lastBackupError = null
            bytes
        }.onFailure {
            Log.e(TAG, "backup failed", it)
            Prefs.lastBackupError = it.message ?: it.javaClass.simpleName
        }
    }

    /** If the file can't be read, assume it holds something. */
    private fun hasContent(ctx: Context, uri: Uri): Boolean =
        runCatching { ctx.contentResolver.openInputStream(uri)!!.use { it.read() != -1 } }.getOrDefault(true)

    /** Restores from a backup zip. Validates data.json before touching anything. */
    suspend fun restore(ctx: Context, uri: Uri): Result<Db> = withContext(Dispatchers.IO) {
        runCatching {
            val staging = File(ctx.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
            ctx.contentResolver.openInputStream(uri)!!.use { DbFile.unzip(it, staging) }
            val db = DbFile.read(File(staging, "data.json")) ?: error(tr("U fajlu nema ispravne baze (data.json)", "The file has no valid data (data.json)", "El archivo no contiene datos válidos (data.json)", "Il file non contiene dati validi (data.json)", "Le fichier ne contient pas de données valides (data.json)"))
            val photos = File(staging, "photos")
            val files = File(staging, "files")
            // Add the new files, save the data, and only then drop what the backup doesn't have.
            DbFile.addFiles(photos, Store.photosDir)
            DbFile.addFiles(files, Store.filesDir)
            Store.replace(db)
            DbFile.prune(Store.photosDir, photos)
            DbFile.prune(Store.filesDir, files)
            staging.deleteRecursively()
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
        // Never replace the existing copy on our own with an empty or unreadable database.
        if (Prefs.dataProblem || Store.db.value.animals.isEmpty()) return Result.success()
        return if (Backup.backupNow(applicationContext).isSuccess) Result.success() else Result.retry()
    }
}
