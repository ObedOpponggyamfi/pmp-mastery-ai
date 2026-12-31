package com.pmpmastery.ai.app

import android.content.Context
import com.pmpmastery.ai.ai_engine.LocalModel
import com.pmpmastery.ai.ai_engine.TutorService
import com.pmpmastery.ai.core.data.*
import com.pmpmastery.ai.core.database.PmpDatabase
import com.pmpmastery.engine.Json
import com.pmpmastery.engine.arr
import com.pmpmastery.engine.n
import com.pmpmastery.engine.obj
import com.pmpmastery.engine.s
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** A set of questions to practise. Kept in the database so practice can go on after the app is closed. */
data class Run(val title: String, val ids: List<String>, val position: Int = 0, val planKind: String = "", val planRef: String = "")

/** Builds and connects the parts of the app (dependency injection by hand). Screens receive this and never create a part themselves. */
class AppContainer(val context: Context, dbName: String = PmpDatabase.FILE) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: PmpDatabase = PmpDatabase.open(context, dbName); val settings = Settings(db.misc()); val questions = Questions(db, settings); val exams = Exams(db, questions); val study = Study(db, questions, exams); val library = Library(context, db, scope)
    val model = LocalModel(context); val tutor = TutorService(db, questions, library, model); val backup = Backup(context) { db }
    private val seeder = Seeder(context, db, questions, settings)
    /** null = getting ready, "" = ready, otherwise the reason that it failed. */
    val ready = MutableStateFlow<String?>(null)
    fun start() { scope.launch(Dispatchers.IO) { ready.value = try { seeder.run(); library.index(); "" } catch (e: Throwable) { android.util.Log.e("pmpmastery", "Start failed", e); e.message ?: "The study content could not be loaded" } } }

    suspend fun saveRun(r: Run?) = settings.set("run", if (r == null) "" else Json.write(mapOf("t" to r.title, "i" to r.ids, "p" to r.position, "k" to r.planKind, "r" to r.planRef)))
    suspend fun loadRun(): Run? = settings.get("run")?.takeIf { it.isNotBlank() }?.let { runCatching { Json.parse(it).obj().let { m -> Run(m.s("t"), m["i"].arr().map { x -> "$x" }, m.n("p")?.toInt() ?: 0, m.s("k"), m.s("r")) } }.getOrNull() }
}
