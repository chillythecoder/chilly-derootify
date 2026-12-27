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
import com.chilly.derootify.model.RootVerdict
import com.chilly.derootify.model.VerificationCheck
import com.chilly.derootify.model.VerificationReport
import com.chilly.derootify.ui.CleanupViewModel
import com.chilly.derootify.ui.theme.AmberIncomplete
import com.chilly.derootify.ui.theme.SuccessGreen
import com.chilly.derootify.ui.theme.SurfaceElevated
import com.chilly.derootify.ui.theme.TextSecondary
import com.chilly.derootify.ui.theme.WarningRed

@Composable
fun VerificationScreen(viewModel: CleanupViewModel, navController: NavController) {
    val session by viewModel.session.collectAsState()
    val report: VerificationReport? = session?.postRebootVerification ?: session?.preRebootVerification

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Root Verification", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Button(
                onClick = { viewModel.runVerification(isPostReboot = session?.rebootRequested == true) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Run Verification Now")
            }
        }

        if (report == null) {
            item { Text("No verification has run yet.", color = TextSecondary) }
        } else {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            verdictLabel(report.verdict),
                            color = verdictColor(report.verdict),
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        if (report.anyCheckIncomplete) {
                            Text(
                                "One or more checks could not complete — this is NOT the same as verified-clean.",
                                color = AmberIncomplete,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            items(report.checks) { check -> CheckRow(check) }
        }
    }
}

@Composable
private fun CheckRow(check: VerificationCheck) {
    val color = when (check.passed) {
        true -> SuccessGreen
        false -> WarningRed
        null -> AmberIncomplete
    }
    Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(check.name, fontWeight = FontWeight.Bold, color = color)
            Text(check.detail, color = TextSecondary, fontSize = 12.sp)
        }
    }
}

private fun verdictLabel(verdict: RootVerdict): String = when (verdict) {
    RootVerdict.ROOT_ACTIVE -> "ROOT ACTIVE"
    RootVerdict.ROOT_COMPONENTS_REMAIN -> "ROOT COMPONENTS REMAIN"
    RootVerdict.ROOT_REMOVED_REBOOT_REQUIRED -> "ROOT REMOVED — REBOOT REQUIRED"
    RootVerdict.CLEANUP_INCOMPLETE -> "CLEANUP INCOMPLETE"
    RootVerdict.VERIFICATION_INCOMPLETE -> "VERIFICATION INCOMPLETE"
    RootVerdict.UNROOTED_VERIFIED -> "UNROOTED — VERIFIED"
}

private fun verdictColor(verdict: RootVerdict): Color = when (verdict) {
    RootVerdict.UNROOTED_VERIFIED -> SuccessGreen
    RootVerdict.ROOT_REMOVED_REBOOT_REQUIRED, RootVerdict.VERIFICATION_INCOMPLETE,
    RootVerdict.CLEANUP_INCOMPLETE -> AmberIncomplete
    RootVerdict.ROOT_ACTIVE, RootVerdict.ROOT_COMPONENTS_REMAIN -> WarningRed
}
