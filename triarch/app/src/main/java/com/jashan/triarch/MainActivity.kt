package com.jashan.triarch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jashan.triarch.ui.AuthScreen
import com.jashan.triarch.ui.Banner
import com.jashan.triarch.ui.C
import com.jashan.triarch.ui.GameScreen
import com.jashan.triarch.ui.HomeScreen
import com.jashan.triarch.ui.LobbyScreen
import com.jashan.triarch.ui.ProfileScreen
import com.jashan.triarch.ui.RulesScreen
import com.jashan.triarch.ui.Splash
import com.jashan.triarch.ui.TriarchTheme
import com.jashan.triarch.vm.AppViewModel
import com.jashan.triarch.vm.Screen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            TriarchTheme {
                val vm: AppViewModel = viewModel()
                Root(vm)
            }
        }
    }
}

@Composable
private fun Root(vm: AppViewModel) {
    BackHandler(enabled = vm.screen == Screen.Profile || vm.screen == Screen.Rules || vm.screen == Screen.Lobby) {
        vm.onBack()
    }
    Box(Modifier.fillMaxSize().background(C.Charcoal).safeDrawingPadding()) {
        if (vm.booting) {
            Splash()
        } else {
            Crossfade(targetState = vm.screen, animationSpec = tween(220), label = "screen") { s ->
                when (s) {
                    Screen.Auth -> AuthScreen(vm)
                    Screen.Home -> HomeScreen(vm)
                    Screen.Profile -> ProfileScreen(vm)
                    Screen.Rules -> RulesScreen(vm)
                    Screen.Lobby -> LobbyScreen(vm)
                    Screen.Game -> GameScreen(vm)
                }
            }
        }
        Banner(vm.message, vm.offline) { vm.message = null }
    }
}
