package com.chilly.derootify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.chilly.derootify.Routes
import com.chilly.derootify.model.CleanupOperation
import com.chilly.derootify.model.CleanupPhase
import com.chilly.derootify.model.OperationStatus
import com.chilly.derootify.ui.CleanupViewModel
import com.chilly.derootify.ui.theme.AmberIncomplete
import com.chilly.derootify.ui.theme.SuccessGreen
import com.chilly.derootify.ui.theme.SurfaceElevated
import com.chilly.derootify.ui.theme.TextSecondary
import com.chilly.derootify.ui.theme.WarningRed

@Composable
fun CleanupScreen(viewModel: CleanupViewModel, navController: NavController) {
    val session by viewModel.session.collectAsState()
    val operations by viewModel.cleanupOperations.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Cleanup", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Phase: ${session?.currentPhase?.name ?: "No session"}", color = TextSecondary)
        }

        if (session == null) {
            item {
                Text(
                    "Run \"Scan Headset\" from Device Information first to build a cleanup plan.",
                    color = TextSecondary
                )
            }
        } else {
            item {
                val inventory = session?.initialInventory.orEmpty()
                Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Cleanup plan: ${inventory.size} component(s) identified", fontWeight = FontWeight.Bold)
                        if (inventory.isEmpty()) {
                            Text("No Tiramisu/SukiSU components were found.", color = SuccessGreen)
                        }
                    }
                }
            }

            items(session?.initialInventory.orEmpty()) { component ->
                Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(component.displayName, fontWeight = FontWeight.Bold)
                        Text(component.location, color = TextSecondary, fontSize = 12.sp)
                        Text("Evidence: ${component.evidence}", color = TextSecondary, fontSize = 12.sp)
                        Text(component.reasonIdentified, fontSize = 12.sp)
                        Text("Removal support: ${component.removalSupport}", fontSize = 12.sp)
                    }
                }
            }

            if (session?.currentPhase == CleanupPhase.CLEANUP_PLAN) {
                item {
                    Button(onClick = { viewModel.runCleanup() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Run Cleanup")
                    }
                }
            }

            if (operations.isNotEmpty()) {
                item { Text("Operations", fontWeight = FontWeight.Bold) }
                items(operations) { op -> OperationRow(op) }
            }

            if (session?.currentPhase == CleanupPhase.AWAITING_REBOOT) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                "A normal reboot is required to finish clearing kernel-module state. This is a NORMAL reboot only — never a factory reset.",
                                color = AmberIncomplete
                            )
                            Button(
                                onClick = { viewModel.rebootNormally() },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            ) {
                                Text("Reboot Headset Normally")
                            }
                        }
                    }
                }
            }

            if (session?.currentPhase == CleanupPhase.FINAL_REPORT) {
                item {
                    Button(
                        onClick = { navController.navigate(Routes.VERIFICATION) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("View Verification Report")
                    }
                }
            }
        }
    }
}

@Composable
private fun OperationRow(operation: CleanupOperation) {
    val color = statusColor(operation.status)
    Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(operation.component.displayName, fontWeight = FontWeight.Bold)
            Text(operation.status.name, color = color, fontSize = 12.sp)
            operation.rawOutput?.let { Text(it, color = TextSecondary, fontSize = 11.sp) }
        }
    }
}

private fun statusColor(status: OperationStatus): Color = when (status) {
    OperationStatus.REMOVED, OperationStatus.ALREADY_ABSENT -> SuccessGreen
    OperationStatus.REQUIRES_REBOOT -> AmberIncomplete
    OperationStatus.FAILED_PERMISSION_DENIED, OperationStatus.FAILED_COMMAND_ERROR -> WarningRed
    else -> TextSecondary
}
