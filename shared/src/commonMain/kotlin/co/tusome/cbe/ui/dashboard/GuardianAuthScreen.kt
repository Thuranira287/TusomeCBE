package co.tusome.cbe.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.LoginRequest
import co.tusome.cbe.data.remote.SignupRequest
import co.tusome.cbe.data.remote.TusomeApiClient
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Replaces the placeholder "guardian-demo-XXXX" ID App.kt previously generated —
 * that had no real account behind it, which is exactly why the backend's dashboard
 * routes couldn't verify a guardian's identity and had to stay open (see
 * Application.kt's dashboard route doc comment). A real signed-in guardian account
 * closes that gap: onAuthenticated returns the account's real userId, which the
 * backend can now check against a GuardianLink record.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuardianAuthScreen(onAuthenticated: (guardianUserId: String) -> Unit) {
    val apiClient: TusomeApiClient = koinInject()
    val coroutineScope = rememberCoroutineScope()
    var isSignupMode by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayHandle by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(topBar = { TopAppBar(title = { Text(if (isSignupMode) "Parent/Guardian Sign Up" else "Parent/Guardian Log In") }) }) { padding ->
        Column(Modifier.padding(padding).padding(16.dp).fillMaxSize()) {
            OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(password, { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth())
            if (isSignupMode) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(displayHandle, { displayHandle = it }, label = { Text("Your name") }, modifier = Modifier.fillMaxWidth())
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(16.dp))
            Button(
                enabled = !isSubmitting && email.isNotBlank() && password.isNotBlank(),
                onClick = {
                    isSubmitting = true
                    coroutineScope.launch {
                        try {
                            val response = if (isSignupMode) {
                                apiClient.signup(SignupRequest(email, password, role = "GUARDIAN", displayHandle = displayHandle.ifBlank { email }))
                            } else {
                                apiClient.login(LoginRequest(email, password))
                            }
                            onAuthenticated(response.userId)
                        } catch (e: Exception) {
                            error = if (isSignupMode) "Couldn't create that account — email may already be in use." else "Incorrect email or password."
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (isSubmitting) "Please wait..." else if (isSignupMode) "Sign Up" else "Log In") }

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { isSignupMode = !isSignupMode }) {
                Text(if (isSignupMode) "Already have an account? Log in" else "New here? Sign up")
            }
        }
    }
}
