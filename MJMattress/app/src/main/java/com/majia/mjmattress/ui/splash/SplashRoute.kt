package com.majia.mjmattress.ui.splash

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.majia.mjmattress.ui.splash.SmartRestSplashScreen
import com.majia.mjmattress.app.UserManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class SplashViewModel @Inject constructor() : ViewModel() {
    private val nextState = MutableStateFlow(Next.Pending)
    val next: StateFlow<Next> = nextState

    init {
        viewModelScope.launch {
            delay(1_000)
            if (!UserManager.isLoggedIn) {
                nextState.value = Next.Login
                return@launch
            }
            UserManager.loadDevices()
            nextState.value = if (UserManager.isLoggedIn) Next.Home else Next.Login
        }
    }

    enum class Next { Pending, Login, Home }
}

@Composable
fun SplashRoute(
    onLogin: () -> Unit,
    onHome: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewModel) {
        var left = false
        viewModel.next.collect { next ->
            if (left) return@collect
            when (next) {
                SplashViewModel.Next.Login -> {
                    left = true
                    onLogin()
                }
                SplashViewModel.Next.Home -> {
                    left = true
                    onHome()
                }
                SplashViewModel.Next.Pending -> Unit
            }
        }
    }
    Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Color.Black) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            SmartRestSplashScreen()
        }
    }
}
