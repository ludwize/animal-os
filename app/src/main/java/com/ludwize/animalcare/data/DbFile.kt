package com.ludwize.animalcare.data

import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Reading and writing data.json and backup zips; no Android classes, so it can be unit tested. */
object DbFile {
    /** [damaged]: data.json existed but could not be read. [lost]: and there was no previous version either. */
    class Loaded(val db: Db, val damaged: Boolean = false, val lost: Boolean = false)

    fun previous(f: File) = File(f.path + ".bak")

    fun read(f: File): Db? = runCatching {
        if (f.exists()) JsonFmt.decodeFromString(Db.serializer(), f.readText()) else null
    }.getOrNull()

    /** An unreadable data.json is moved aside (never overwritten) and the previous version is used. */
    fun load(f: File, now: Long = System.currentTimeMillis()): Loaded {
        read(f)?.let { return Loaded(it) }
        val damaged = f.exists()
        if (damaged) f.renameTo(File(f.path + ".unreadable-$now"))
        val old = read(previous(f))
        return Loaded(old ?: Db(), damaged, lost = damaged && old == null)
    }

    /** Atomic write that keeps the version it replaces next to the file. */
    fun write(f: File, db: Db) {
        if (f.exists()) replace(previous(f)) { out -> f.inputStream().use { it.copyTo(out) } }
        replace(f) { it.write(JsonFmt.encodeToString(Db.serializer(), db).toByteArray()) }
    }

    private fun replace(target: File, content: (OutputStream) -> Unit) {
        val tmp = File(target.path + ".tmp")
        FileOutputStream(tmp).use { content(it); it.fd.sync() }
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    fun writeZip(out: OutputStream, db: Db, photos: File, files: File) {
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(JsonFmt.encodeToString(Db.serializer(), db).toByteArray())
            zip.closeEntry()
            for ((dir, prefix) in listOf(photos to "photos/", files to "files/")) {
                dir.listFiles()?.filter { it.isFile }?.forEach { f ->
                    zip.putNextEntry(ZipEntry(prefix + f.name))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    /**
     * Puts the files from [from] into [into], then call [prune]. Nothing that was there is deleted here,
     * and each file appears whole or not at all, so a failure half way loses nothing.
     */
    fun addFiles(from: File, into: File) {
        into.mkdirs()
        from.listFiles()?.filter { it.isFile }?.forEach { f ->
            val target = File(into, f.name)
            if (target.isFile && target.length() == f.length()) return@forEach
            val tmp = File(into, f.name + ".tmp")
            try {
                replace(target) { out -> f.inputStream().use { it.copyTo(out) } }
            } finally {
                tmp.delete()
            }
        }
    }

    /** Deletes files in [dir] that [from] does not have. */
    fun prune(dir: File, from: File) {
        val keep = from.list()?.toSet().orEmpty()
        dir.listFiles()?.filter { it.isFile && it.name !in keep }?.forEach { it.delete() }
    }

    fun unzip(input: InputStream, into: File) {
        ZipInputStream(input).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.isDirectory || e.name.contains("..")) continue
                val out = File(into, e.name)
                out.parentFile?.mkdirs()
                out.outputStream().use { zip.copyTo(it) }
            }
        }
    }
}
