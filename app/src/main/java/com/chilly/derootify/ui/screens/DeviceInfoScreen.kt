package com.chilly.derootify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.chilly.derootify.ui.CleanupViewModel
import com.chilly.derootify.ui.theme.AmberIncomplete
import com.chilly.derootify.ui.theme.SuccessGreen
import com.chilly.derootify.ui.theme.SurfaceElevated
import com.chilly.derootify.ui.theme.TextSecondary

@Composable
fun DeviceInfoScreen(viewModel: CleanupViewModel, navController: NavController) {
    val session by viewModel.session.collectAsState()
    val device = session?.deviceInfo

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Device Information", fontSize = 22.sp, fontWeight = FontWeight.Bold)

        Button(onClick = { viewModel.startAuditAndBuildSession() }, modifier = Modifier.fillMaxWidth()) {
            Text("Scan Headset")
        }

        if (device == null) {
            Text("No scan has been run yet, or the device isn't connected.", color = TextSecondary)
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow("Manufacturer", device.manufacturer)
                    InfoRow("Model", device.model)
                    InfoRow("Codename", device.rawDeviceProp)
                    InfoRow(
                        "Known Tiramisu target",
                        if (device.isKnownSupportedTarget) {
                            "Yes — ${device.codename?.label}"
                        } else {
                            "Not a documented Tiramisu target codename"
                        },
                        highlight = if (device.isKnownSupportedTarget) SuccessGreen else AmberIncomplete
                    )
                    InfoRow("Android version", device.androidRelease)
                    InfoRow("SDK level", device.sdkInt.toString())
                    InfoRow("Kernel release", device.kernelRelease)
                    InfoRow("Security patch", device.securityPatch)
                    InfoRow("Build fingerprint", device.buildFingerprint)
                    InfoRow("Shell UID", device.shellUid.toString())
                    InfoRow(
                        "Shell is root",
                        if (device.isShellRoot) "Yes" else "No",
                        highlight = if (device.isShellRoot) AmberIncomplete else SuccessGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, highlight: androidx.compose.ui.graphics.Color? = null) {
    Column {
        Text(label, color = TextSecondary, fontSize = 12.sp)
        Text(value, color = highlight ?: androidx.compose.ui.graphics.Color.White)
    }
}
