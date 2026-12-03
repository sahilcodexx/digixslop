package com.unscroll.app

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.unscroll.app.service.BlockingService
import com.unscroll.app.ui.BlockedScreen
import com.unscroll.app.ui.UnscrollTheme

/** Run with: adb shell am instrument -w com.unscroll.app.test/com.unscroll.app.OverlaySmokeTest */
class OverlaySmokeTest : Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val result=Bundle()
        try {
            runOnMainSync {
                val owner=BlockingService.OverlayOwner()
                check(owner.lifecycle.currentState==Lifecycle.State.RESUMED)
                check(owner.savedStateRegistry.isRestored)
                val recomposer=Recomposer(AndroidUiDispatcher.Main)
                val view=ComposeView(targetContext).apply {
                    setParentCompositionContext(recomposer)
                    setViewTreeLifecycleOwner(owner)
                    setViewTreeSavedStateRegistryOwner(owner)
                    setContent { UnscrollTheme { BlockedScreen("Test app","Daily limit reached",{},{}) } }
                }
                // A service overlay has no Activity; composition must find both tree owners.
                view.createComposition()
                check(view.hasComposition)
                view.disposeComposition()
                check(!view.hasComposition)
                recomposer.cancel()
                owner.destroy()
                check(owner.lifecycle.currentState==Lifecycle.State.DESTROYED)
            }
            result.putString("stream","Overlay composition and lifecycle passed")
            finish(Activity.RESULT_OK,result)
        } catch (error: Throwable) {
            result.putString("stream",error.stackTraceToString())
            finish(Activity.RESULT_CANCELED,result)
        }
    }
}
