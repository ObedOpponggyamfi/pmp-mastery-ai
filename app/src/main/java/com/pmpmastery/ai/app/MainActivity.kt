package com.pmpmastery.ai.app
import androidx.activity.compose.setContent
class MainActivity : androidx.activity.ComponentActivity() { override fun onCreate(s: android.os.Bundle?) { super.onCreate(s); val db = com.pmpmastery.ai.core.database.PmpDatabase.open(this); setContent { androidx.compose.material3.Text("PMP ${db.isOpen}") } } }
