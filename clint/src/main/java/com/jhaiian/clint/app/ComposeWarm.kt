package com.jhaiian.clint.app

import android.app.Activity
import android.view.ViewGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/** (v2041) تسخين Compose مرة واحدة: رسم صغير مخفي بيحمّل المحرك والخطوط قبل أول دخول للمتصفح. */
object ComposeWarm {
    private class Owner : SavedStateRegistryOwner {
        val registry = LifecycleRegistry(this)
        val controller = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry
    }

    fun run(act: Activity) {
        val root = act.findViewById<ViewGroup>(android.R.id.content) ?: return
        val owner = Owner()
        owner.controller.performRestore(null)
        owner.registry.currentState = Lifecycle.State.RESUMED
        val view = ComposeView(act)
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        view.translationX = -10000f
        view.setContent {
            MaterialTheme {
                FloatingActionButton(onClick = {}) { Icon(Icons.Filled.Add, contentDescription = null) }
                Text("تجهيز Abc 0123")
            }
        }
        root.addView(view, ViewGroup.LayoutParams(1, 1))
        view.postDelayed({
            root.removeView(view)
            owner.registry.currentState = Lifecycle.State.DESTROYED
        }, 300L)
    }
}
