package com.pmpmastery.ai

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

object Shots {
    /** Gradle copies this folder off the device after the run. */
    fun dir(c: Context): File = File(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: "${c.getExternalFilesDir(null)}/shots").apply { mkdirs() }
    fun take(n: String) { val i = InstrumentationRegistry.getInstrumentation(); Thread.sleep(450); val b = i.uiAutomation.takeScreenshot() ?: return; File(dir(i.targetContext), "$n.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it) } }
}
