package com.ludwize.animalcare

import com.ludwize.animalcare.data.Animal
import com.ludwize.animalcare.data.Db
import com.ludwize.animalcare.data.DbFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File

class DbFileTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun db(name: String) = Db(animals = listOf(Animal(id = "a", name = name)))
    private val file get() = File(tmp.root, "data.json")

    @Test fun writeKeepsPreviousVersion() {
        DbFile.write(file, db("one"))
        DbFile.write(file, db("two"))
        assertEquals("two", DbFile.load(file).db.animals.single().name)
        assertEquals("one", DbFile.read(DbFile.previous(file))!!.animals.single().name)
    }

    @Test fun unreadableFileFallsBackAndIsKept() {
        DbFile.write(file, db("one"))
        DbFile.write(file, db("two"))
        file.writeText("{broken")
        val loaded = DbFile.load(file, now = 5)
        assertTrue(loaded.damaged)
        assertFalse(loaded.lost)
        assertEquals("one", loaded.db.animals.single().name)
        assertEquals("{broken", File(tmp.root, "data.json.unreadable-5").readText())
    }

    @Test fun unreadableFileWithoutPreviousIsReportedAsLost() {
        file.writeText("{broken")
        assertTrue(DbFile.load(file).lost)
        assertFalse(DbFile.load(File(tmp.root, "new.json")).damaged)
    }

    @Test fun backupZipRoundTripAndOldDataStillReads() {
        val photos = tmp.newFolder("photos").also { File(it, "p.jpg").writeText("img") }
        val out = ByteArrayOutputStream()
        DbFile.writeZip(out, db("one"), photos, tmp.newFolder("files"))
        val into = tmp.newFolder("restore")
        DbFile.unzip(out.toByteArray().inputStream(), into)
        assertEquals("one", DbFile.read(File(into, "data.json"))!!.animals.single().name)
        assertEquals("img", File(into, "photos/p.jpg").readText())
        // data written before baseAt existed
        file.writeText("""{"version":1,"reminders":[{"id":"r","animalId":"a","title":"t","at":1}]}""")
        assertEquals(null, DbFile.read(file)!!.reminders.single().baseAt)
    }

    @Test fun failedRestoreKeepsExistingFiles() {
        val have = tmp.newFolder("have").also { File(it, "old.jpg").writeText("old") }
        val from = tmp.newFolder("from").also { File(it, "new.jpg").writeText("new") }
        File(have, "new.jpg/blocker").apply { parentFile!!.mkdirs(); writeText("x") } // makes the copy fail
        assertTrue(runCatching { DbFile.addFiles(from, have) }.isFailure)
        assertEquals("old", File(have, "old.jpg").readText())
        File(have, "new.jpg").deleteRecursively()
        DbFile.addFiles(from, have)
        DbFile.prune(have, from)
        assertEquals(listOf("new.jpg"), have.list()!!.toList())
    }
}
