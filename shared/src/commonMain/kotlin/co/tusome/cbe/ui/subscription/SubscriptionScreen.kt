package co.tusome.cbe.ui.subscription

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(payingForLearnerProfileId: String? = null, onBack: () -> Unit = {}) {
    val viewModel: SubscriptionViewModel = koinInject()
    val state by viewModel.state.collectAsState()

    LaunchedEffect(payingForLearnerProfileId) { viewModel.start(payingForLearnerProfileId) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (payingForLearnerProfileId != null) "Restore Access" else "Subscription") },
            navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
        )
    }) { padding ->
        Column(Modifier.padding(padding).padding(16.dp).fillMaxSize()) {
            if (payingForLearnerProfileId != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("This learner's subscription has ended", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Their dashboard is locked until it's renewed. You can pay for them below — " +
                            "this doesn't require them to do anything on their end.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            state.subscription?.let { sub ->
                val daysLeft = ((sub.trialEndsAt - currentTimeMillisApprox()) / (24 * 60 * 60 * 1000)).coerceAtLeast(0)
                when (sub.status) {
                    "TRIAL" -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Free trial — $daysLeft day(s) left", style = MaterialTheme.typography.titleMedium)
                                Text("After your trial, it's KES ${sub.monthlyPriceKes}/month.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    "ACTIVE" -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Column(Modifier.padding(16.dp)) {
                                Text("You're subscribed", style = MaterialTheme.typography.titleMedium)
                                Text("KES ${sub.monthlyPriceKes}/month", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    "EXPIRED" -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Your free trial has ended", style = MaterialTheme.typography.titleMedium)
                                Text("Subscribe for KES ${sub.monthlyPriceKes}/month to keep going.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            if (state.subscription?.status != "ACTIVE") {
                Text("Pay with", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    FilterChip(selected = state.selectedProvider == "MPESA", onClick = { viewModel.selectProvider("MPESA") }, label = { Text("M-Pesa") })
                    FilterChip(selected = state.selectedProvider == "AIRTEL", onClick = { viewModel.selectProvider("AIRTEL") }, label = { Text("Airtel Money") })
                }
                OutlinedTextField(
                    value = state.phoneNumber, onValueChange = viewModel::setPhoneNumber,
                    label = { Text("Phone number (e.g. 07XXXXXXXX)") }, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    enabled = !state.isInitiating && !state.isPolling,
                    onClick = { viewModel.pay() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        when {
                            state.isInitiating -> "Sending request..."
                            state.isPolling -> "Waiting for payment..."
                            else -> "Subscribe"
                        }
                    )
                }

                state.paymentMessage?.let {
                    Spacer(Modifier.height(12.dp))
                    Card { Text(it, modifier = Modifier.padding(12.dp)) }
                }
                if (state.isPolling) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Check your phone for the payment prompt.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                state.error?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

// Compose Multiplatform has no built-in "now" — reuse the same pattern as elsewhere
// in the app (co.tusome.cbe.platform.currentTimeMillis) rather than invent a second one.
private fun currentTimeMillisApprox(): Long = co.tusome.cbe.platform.currentTimeMillis()
