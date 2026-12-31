package com.pmpmastery.ai.core.data

import android.content.Context
import android.net.Uri
import com.pmpmastery.ai.core.database.PmpDatabase
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A backup is one zip file with the database. Books are left out because they are large, and can be added again. */
class Backup(private val c: Context, private val db: () -> PmpDatabase) {
    suspend fun save(to: Uri) = withContext(Dispatchers.IO) {
        db().openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        c.contentResolver.openOutputStream(to, "wt")!!.use { o -> ZipOutputStream(o).use { z -> z.putNextEntry(ZipEntry("info.txt")); z.write("PMP Mastery AI backup\nversion=${PmpDatabase.VERSION}\n".toByteArray()); z.closeEntry(); z.putNextEntry(ZipEntry("data.db")); c.getDatabasePath(PmpDatabase.FILE).inputStream().use { it.copyTo(z) }; z.closeEntry() } }
    }
    /** Checks the file completely before touching the present data. The swap happens on the next start of the app. */
    suspend fun check(from: Uri): String? = withContext(Dispatchers.IO) {
        val t = File(c.filesDir, "restore.db"); t.delete(); var v = 0
        try { c.contentResolver.openInputStream(from)!!.use { i -> ZipInputStream(i).use { z -> while (true) { val e = z.nextEntry ?: break; when (e.name) { "info.txt" -> v = Regex("version=(\\d+)").find(String(z.readBytes()))?.groupValues?.get(1)?.toInt() ?: 0; "data.db" -> t.outputStream().use { z.copyTo(it) } } } } } } catch (e: Exception) { t.delete(); return@withContext "This file could not be opened." }
        if (v == 0 || !t.exists()) { t.delete(); return@withContext "This is not a PMP Mastery AI backup." }
        if (v > PmpDatabase.VERSION) { t.delete(); return@withContext "This backup was made by a newer version of the app. Update the app first." }
        val ok = runCatching { android.database.sqlite.SQLiteDatabase.openDatabase(t.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY).use { d -> d.rawQuery("PRAGMA integrity_check", null).use { it.moveToFirst() && it.getString(0) == "ok" } && d.rawQuery("SELECT COUNT(*) FROM question", null).use { it.moveToFirst() } } }.getOrDefault(false)
        if (!ok) { t.delete(); "The backup is damaged, so nothing was changed." } else null
    }
    companion object {
        /** Called before the database opens. Keeps the old file until the new one is in place. */
        fun applyPending(c: Context) { val t = File(c.filesDir, "restore.db"); val go = File(c.filesDir, "restore.go"); if (!go.exists()) { t.delete(); return }
            val d = c.getDatabasePath(PmpDatabase.FILE); val old = File(d.path + ".old"); old.delete(); if (d.exists()) d.renameTo(old); listOf("-wal", "-shm").forEach { File(d.path + it).delete() }; d.parentFile?.mkdirs()
            if (t.exists() && runCatching { t.copyTo(d, true) }.isSuccess) { old.delete() } else if (old.exists()) old.renameTo(d); t.delete(); go.delete() }
    }
    fun confirm() { File(c.filesDir, "restore.go").writeText("1") }
}
