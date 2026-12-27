package com.chilly.derootify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.chilly.derootify.ui.CleanupViewModel
import com.chilly.derootify.ui.theme.SurfaceElevated
import com.chilly.derootify.ui.theme.TextSecondary
import com.chilly.derootify.ui.theme.WarningRed

@Composable
fun ConnectionScreen(viewModel: CleanupViewModel, navController: NavController) {
    val error by viewModel.uiError.collectAsState()

    var pairHost by remember { mutableStateOf("") }
    var pairPort by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var connectHost by remember { mutableStateOf("") }
    var connectPort by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Wireless Debugging Setup", fontSize = 22.sp, fontWeight = FontWeight.Bold)

        InstructionsCard()

        Text("1. Pair", fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = pairHost, onValueChange = { pairHost = it },
            label = { Text("Headset IP address") }, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pairPort, onValueChange = { pairPort = it },
            label = { Text("Pairing port") }, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pairingCode, onValueChange = { pairingCode = it },
            label = { Text("Six-digit pairing code") }, modifier = Modifier.fillMaxWidth()
        )

        Text("2. Connect", fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = connectHost, onValueChange = { connectHost = it },
            label = { Text("Headset IP address (connect)") }, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = connectPort, onValueChange = { connectPort = it },
            label = { Text("Connect port (shown on main Wireless debugging screen)") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val pPort = pairPort.toIntOrNull()
                val cPort = connectPort.toIntOrNull()
                if (pPort != null && cPort != null && pairHost.isNotBlank() && pairingCode.isNotBlank()) {
                    viewModel.pairAndConnect(pairHost, pPort, pairingCode, connectHost.ifBlank { pairHost }, cPort)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Pair and Connect")
        }

        if (error != null) {
            Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated)) {
                Text(
                    error ?: "",
                    color = WarningRed,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun InstructionsCard() {
    Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                "Open the headset's Settings > System > Developer.",
                "Enable Wireless debugging.",
                "Tap \"Pair device with pairing code\".",
                "Enter the IP, port, and 6-digit code shown there below.",
                "The connect port on the main Wireless debugging screen is usually different from the pairing port — enter both."
            ).forEachIndexed { index, line ->
                Text("${index + 1}. $line", color = TextSecondary, fontSize = 13.sp)
            }
        }
    }
}
