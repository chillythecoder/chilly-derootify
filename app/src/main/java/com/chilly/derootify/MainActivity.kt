package com.chilly.derootify

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.chilly.derootify.ui.CleanupViewModel
import com.chilly.derootify.ui.screens.CleanupScreen
import com.chilly.derootify.ui.screens.ConnectionScreen
import com.chilly.derootify.ui.screens.DeviceInfoScreen
import com.chilly.derootify.ui.screens.MainScreen
import com.chilly.derootify.ui.screens.VerificationScreen
import com.chilly.derootify.ui.theme.ChillyDeRootifyTheme

object Routes {
    const val MAIN = "main"
    const val CONNECTION = "connection"
    const val DEVICE_INFO = "device_info"
    const val CLEANUP = "cleanup"
    const val VERIFICATION = "verification"
}

class MainActivity : ComponentActivity() {

    private val viewModel: CleanupViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ChillyDeRootifyTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()
                    NavHost(navController = navController, startDestination = Routes.MAIN) {
                        composable(Routes.MAIN) {
                            MainScreen(viewModel = viewModel, navController = navController)
                        }
                        composable(Routes.CONNECTION) {
                            ConnectionScreen(viewModel = viewModel, navController = navController)
                        }
                        composable(Routes.DEVICE_INFO) {
                            DeviceInfoScreen(viewModel = viewModel, navController = navController)
                        }
                        composable(Routes.CLEANUP) {
                            CleanupScreen(viewModel = viewModel, navController = navController)
                        }
                        composable(Routes.VERIFICATION) {
                            VerificationScreen(viewModel = viewModel, navController = navController)
                        }
                    }
                }
            }
        }
    }
}
