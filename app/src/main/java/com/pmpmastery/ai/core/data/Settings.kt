package com.pmpmastery.ai.core.data

import com.pmpmastery.ai.core.database.MiscDao
import com.pmpmastery.ai.core.database.UserSetting
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Prefs(private val m: Map<String, String> = emptyMap()) {
    val theme get() = m["theme"] ?: "SYSTEM"; val text get() = m["text"]?.toFloatOrNull() ?: 1f; val shuffle get() = m["shuffle"] != "0"; val instant get() = m["instant"] != "0"
    val reminder get() = m["reminder"] == "1"; val reminderAt get() = m["reminderAt"]?.toIntOrNull() ?: (19 * 60); val secondsPerQuestion get() = m["spq"]?.toIntOrNull() ?: 80
    val expertOnly get() = m["expertOnly"] == "1"; val useModel get() = m["useModel"] == "1"; val searchBooks get() = m["searchBooks"] != "0"; val welcomed get() = m["welcomed"] == "1"
}
class Settings(private val dao: MiscDao) {
    val flow: Flow<Prefs> = dao.watchSettings().map { l -> Prefs(l.associate { it.key to it.value }) }
    suspend fun set(k: String, v: Any) = dao.setting(UserSetting(k, when (v) { true -> "1"; false -> "0"; else -> v.toString() }))
    suspend fun get(k: String): String? = dao.setting(k)
}
