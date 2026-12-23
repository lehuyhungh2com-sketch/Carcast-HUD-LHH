package com.example.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.R
import com.example.data.CarCastPreferencesRepository
import com.example.data.CarCastStateHolder
import com.example.model.CarDisplayMode
import com.example.model.MediaCommand
import com.example.service.CarTouchAccessibilityService
import com.example.voice.VoiceCommandController
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class CarCastMainScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

    private val prefsRepo = CarCastPreferencesRepository(carContext.applicationContext)

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        CarCastStateHolder.ensureMediaSession(carContext.applicationContext)
        lifecycleScope.launch {
            CarCastStateHolder.projectionState.collectLatest {
                invalidate()
            }
        }
        lifecycleScope.launch {
            CarTouchAccessibilityService.isRunning.collectLatest {
                invalidate()
            }
        }
        lifecycleScope.launch {
            prefsRepo.settingsFlow.collectLatest { settings ->
                CarCastStateHolder.updateAppSettings(settings)
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val state = CarCastStateHolder.projectionState.value

        val micIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_car_mic)
        ).build()

        // Max 4 actions in NavigationTemplate ActionStrip for strict Android Auto host compliance
        val actionStripBuilder = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle(state.carDisplayMode.shortCarLabel)
                    .setBackgroundColor(CarColor.PRIMARY)
                    .setOnClickListener {
                        val nextMode = when (state.carDisplayMode) {
                            CarDisplayMode.COCKPIT_HOME -> CarDisplayMode.MEDIA_TV
                            CarDisplayMode.MEDIA_TV -> CarDisplayMode.MIRROR_PHONE
                            CarDisplayMode.MIRROR_PHONE -> CarDisplayMode.COCKPIT_HOME
                        }
                        CarCastStateHolder.setCarDisplayMode(nextMode)
                        invalidate()
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(micIcon)
                    .setOnClickListener {
                        val ok = VoiceCommandController.toggleListening(carContext.applicationContext)
                        if (!ok) {
                            CarToast.makeText(
                                carContext,
                                "Hãy cấp quyền Micro trong CarCast HUD trên S24 Ultra.",
                                CarToast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    .build()
            )

        when (state.carDisplayMode) {
            CarDisplayMode.COCKPIT_HOME -> {
                actionStripBuilder.addAction(
                    Action.Builder()
                        .setTitle(if (state.isPhoneBlackoutActive) "Bật ĐT" else "Tối ĐT")
                        .setOnClickListener {
                            CarCastStateHolder.togglePhoneBlackout()
                            invalidate()
                        }
                        .build()
                )
            }
            CarDisplayMode.MEDIA_TV -> {
                actionStripBuilder.addAction(
                    Action.Builder()
                        .setTitle("Quay lại")
                        .setOnClickListener {
                            CarCastStateHolder.dispatchMediaCommand(
                                carContext.applicationContext,
                                MediaCommand.WEB_BACK
                            )
                        }
                        .build()
                )
                actionStripBuilder.addAction(
                    Action.Builder()
                        .setTitle("Buồng lái")
                        .setOnClickListener {
                            CarCastStateHolder.setCarDisplayMode(CarDisplayMode.COCKPIT_HOME)
                            invalidate()
                        }
                        .build()
                )
            }
            CarDisplayMode.MIRROR_PHONE -> {
                actionStripBuilder.addAction(
                    Action.Builder()
                        .setTitle("Quay lại")
                        .setOnClickListener {
                            if (!CarTouchAccessibilityService.performBack()) {
                                CarToast.makeText(
                                    carContext,
                                    "Hãy bật Trợ năng CarCast HUD trên S24 Ultra.",
                                    CarToast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .build()
                )
                actionStripBuilder.addAction(
                    Action.Builder()
                        .setTitle("Home ĐT")
                        .setOnClickListener {
                            if (!CarTouchAccessibilityService.performHome()) {
                                CarToast.makeText(
                                    carContext,
                                    "Hãy bật Trợ năng CarCast HUD trên S24 Ultra.",
                                    CarToast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .build()
                )
            }
        }

        val templateBuilder = NavigationTemplate.Builder()
            .setActionStrip(actionStripBuilder.build())

        // Action.PAN + Previous / Play-Pause / Next (4 actions max)
        if (carContext.carAppApiLevel >= 2) {
            val prevIcon = CarIcon.Builder(
                IconCompat.createWithResource(carContext, R.drawable.ic_car_prev)
            ).build()
            val playPauseIcon = CarIcon.Builder(
                IconCompat.createWithResource(carContext, R.drawable.ic_car_play_pause)
            ).build()
            val nextIcon = CarIcon.Builder(
                IconCompat.createWithResource(carContext, R.drawable.ic_car_next)
            ).build()

            val mapActionStrip = ActionStrip.Builder()
                .addAction(Action.PAN)
                .addAction(
                    Action.Builder()
                        .setIcon(prevIcon)
                        .setOnClickListener {
                            CarCastStateHolder.dispatchMediaCommand(
                                carContext.applicationContext,
                                MediaCommand.PREVIOUS
                            )
                        }
                        .build()
                )
                .addAction(
                    Action.Builder()
                        .setIcon(playPauseIcon)
                        .setOnClickListener {
                            CarCastStateHolder.dispatchMediaCommand(
                                carContext.applicationContext,
                                MediaCommand.PLAY_PAUSE
                            )
                        }
                        .build()
                )
                .addAction(
                    Action.Builder()
                        .setIcon(nextIcon)
                        .setOnClickListener {
                            CarCastStateHolder.dispatchMediaCommand(
                                carContext.applicationContext,
                                MediaCommand.NEXT
                            )
                        }
                        .build()
                )
                .build()

            templateBuilder.setMapActionStrip(mapActionStrip)
        }

        return templateBuilder.build()
    }
}
