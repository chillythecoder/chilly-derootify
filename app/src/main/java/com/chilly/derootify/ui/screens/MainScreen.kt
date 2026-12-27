package com.chilly.derootify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.chilly.derootify.Routes
import com.chilly.derootify.model.ConnectionState
import com.chilly.derootify.ui.CleanupViewModel
import com.chilly.derootify.ui.theme.AccentBlue
import com.chilly.derootify.ui.theme.SuccessGreen
import com.chilly.derootify.ui.theme.SurfaceElevated
import com.chilly.derootify.ui.theme.TextSecondary
import com.chilly.derootify.ui.theme.WarningRed

@Composable
fun MainScreen(viewModel: CleanupViewModel, navController: NavController) {
    val connectionState by viewModel.connectionState.collectAsState()
    val session by viewModel.session.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("CHILLY DEROOTIFY", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(
                "META QUEST ROOT REMOVAL",
                fontSize = 13.sp,
                color = TextSecondary,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        item {
            StatusCard(connectionState = connectionState, deviceModel = session?.deviceInfo?.model)
        }

        item {
            Button(
                onClick = {
                    if (connectionState != ConnectionState.CONNECTED) {
                        navController.navigate(Routes.CONNECTION)
                    } else {
                        navController.navigate(Routes.CLEANUP)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WarningRed)
            ) {
                Text(
                    if (connectionState == ConnectionState.CONNECTED) "REMOVE ROOT" else "CONNECT TO HEADSET",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        items(secondaryActions(connectionState)) { action ->
            OutlinedButton(
                onClick = { navController.navigate(action.route) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(action.label)
            }
        }
    }
}

private data class SecondaryAction(val label: String, val route: String)

private fun secondaryActions(state: ConnectionState): List<SecondaryAction> = listOf(
    SecondaryAction("Scan Headset / Device Information", Routes.DEVICE_INFO),
    SecondaryAction("Verify Root Status", Routes.VERIFICATION),
    SecondaryAction("Connection Settings", Routes.CONNECTION)
)

@Composable
private fun StatusCard(connectionState: ConnectionState, deviceModel: String?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusRow("Connection", connectionLabel(connectionState), connectionState == ConnectionState.CONNECTED)
            StatusRow("Headset", deviceModel ?: "Not scanned yet", deviceModel != null)
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String, positive: Boolean) {
    Text(
        "$label: $value",
        color = if (positive) SuccessGreen else TextSecondary
    )
}

private fun connectionLabel(state: ConnectionState): String = when (state) {
    ConnectionState.DISCONNECTED -> "Not connected"
    ConnectionState.DISCOVERING -> "Discovering…"
    ConnectionState.PAIRING -> "Pairing…"
    ConnectionState.PAIRED_NOT_CONNECTED -> "Paired, not connected"
    ConnectionState.CONNECTING -> "Connecting…"
    ConnectionState.CONNECTED -> "Connected"
    ConnectionState.CONNECTION_LOST -> "Connection lost"
    ConnectionState.ERROR -> "Error"
}
