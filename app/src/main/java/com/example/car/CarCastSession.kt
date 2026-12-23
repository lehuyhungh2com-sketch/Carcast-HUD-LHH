package com.example.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner

class CarCastSession : Session(), SavedStateRegistryOwner {

    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private val surfaceRenderer = CarCastSurfaceRenderer(this)

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                savedStateRegistryController.performAttach()
                savedStateRegistryController.performRestore(null)
            }
        })
        lifecycle.addObserver(surfaceRenderer)
    }

    override fun onCreateScreen(intent: Intent): Screen {
        return CarCastMainScreen(carContext)
    }
}
