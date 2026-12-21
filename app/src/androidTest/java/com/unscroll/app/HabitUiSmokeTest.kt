@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.unscroll.app

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import com.unscroll.app.data.Preferences
import com.unscroll.app.ui.*
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first

/** Transient content only: does not finish onboarding or change theme/permission preferences. */
class HabitUiSmokeTest : Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments);start() }
    override fun onStart() {
        val result=Bundle()
        var activity: MainActivity?=null
        try {
            activity=startActivitySync(Intent(targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            val screen=activity
            val model=UnscrollViewModel(screen.application)
            runBlocking { withTimeout(20_000) { model.installedLoading.first { !it } } }
            listOf("light","dark").forEach { theme ->
                runOnMainSync { screen.setContent { UnscrollTheme(Preferences(theme=theme)) { Scaffold(topBar={TopAppBar(title={Text("Habits")})}) { padding -> Box(Modifier.padding(padding)) { HabitScreen(model) } } } } }
                waitForIdleSync()
                Thread.sleep(800)
                var focused=false
                runOnMainSync { focused=screen.hasWindowFocus() }
                check(focused) { "Unscroll lost focus; no screenshot captured" }
                val bitmap=checkNotNull(uiAutomation.takeScreenshot())
                runOnMainSync { focused=screen.hasWindowFocus() }
                check(focused) { "Unscroll lost focus during capture" }
                File(targetContext.cacheDir,"habits-ui-$theme.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                bitmap.recycle()
            }
            result.putString("stream","Passed: Habits screen rendered in light and dark themes without changing saved preferences or onboarding.")
            runOnMainSync { screen.finish() }
            finish(Activity.RESULT_OK,result)
        } catch(error: Throwable) {
            activity?.let { screen -> runOnMainSync { screen.finish() } }
            result.putString("stream",error.stackTraceToString());finish(Activity.RESULT_CANCELED,result)
        }
    }
}
