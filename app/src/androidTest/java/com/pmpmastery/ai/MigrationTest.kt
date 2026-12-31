package com.pmpmastery.ai

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pmpmastery.ai.core.database.PmpDatabase
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Someone updating from the first release must keep every answer. Builds a version 1 database from its saved schema, then opens it with the current app. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @Test fun historyFromVersionOneSurvives() {
        val test = InstrumentationRegistry.getInstrumentation().context; val app = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-test.db"; app.deleteDatabase(name); app.getDatabasePath(name).parentFile!!.mkdirs()
        val schema = JSONObject(test.assets.open("com.pmpmastery.ai.core.database.PmpDatabase/1.json").bufferedReader().readText()).getJSONObject("database")
        val db = SQLiteDatabase.openOrCreateDatabase(app.getDatabasePath(name), null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) { val e = entities.getJSONObject(i); val table = e.getString("tableName"); fun run(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", table))
            run(e.getString("createSql"))
            e.optJSONArray("indices")?.let { for (j in 0 until it.length()) run(it.getJSONObject(j).getString("createSql")) }
            e.optJSONArray("contentSyncTriggers")?.let { for (j in 0 until it.length()) db.execSQL(it.getString(j)) } }
        val setup = schema.getJSONArray("setupQueries"); for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
        db.execSQL("INSERT INTO performance_record (questionId, sessionId, response, correct, ms, at) VALUES ('PMA-OLD', NULL, 'a', 1, 5000, 1)")
        db.version = 1; db.close()
        val now = PmpDatabase.open(app, name)
        runBlocking { now.openHelper.writableDatabase.query("SELECT correct, changes, confident FROM performance_record").use { c -> c.moveToFirst(); assertEquals(1, c.count); assertEquals(1, c.getInt(0)); assertEquals(0, c.getInt(1)); assertEquals(true, c.isNull(2)) }; assertEquals(0, now.history().all().size) }
        assertEquals(2, now.openHelper.readableDatabase.version); now.close(); app.deleteDatabase(name)
    }
}
