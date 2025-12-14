package ee.oseiva.gmapapp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ee.oseiva.gmapapp.viewmodel.AuthViewModel

@Composable
fun AuthView(
    vm: AuthViewModel,
    onNavigateBack: () -> Unit
) {
    var showRegister by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Back Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            Button(
                onClick = onNavigateBack,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Back")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Messages
        vm.errorMessage?.let { error ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Text(
                    text = error,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        vm.successMessage?.let { success ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Text(
                    text = success,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        // --- Authentication/User Info Section ---
        if (!vm.isLoggedIn) {
            Text(
                text = if (showRegister) "Register Account" else "Log In",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            if (showRegister) {
                OutlinedTextField(
                    value = vm.firstName,
                    onValueChange = { vm.firstName = it },
                    label = { Text("First Name") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    enabled = !vm.isLoading
                )

                OutlinedTextField(
                    value = vm.lastName,
                    onValueChange = { vm.lastName = it },
                    label = { Text("Last Name") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    enabled = !vm.isLoading
                )
            }

            OutlinedTextField(
                value = vm.email,
                onValueChange = { vm.email = it },
                label = { Text("Email") },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                enabled = !vm.isLoading
            )

            OutlinedTextField(
                value = vm.password,
                onValueChange = { vm.password = it },
                label = { Text("Password") },
                // Added PasswordVisualTransformation import
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                enabled = !vm.isLoading
            )

            Button(
                onClick = {
                    if (showRegister) vm.register() else vm.login()
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                enabled = !vm.isLoading && (vm.email != "" && vm.password != "")
            ) {
                if (vm.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(if (showRegister) "Register" else "Login")
                }
            }

            TextButton(
                onClick = {
                    showRegister = !showRegister
                    vm.clearMessages() // Clear messages when switching forms
                },
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(if (showRegister) "Already have an account? Log In" else "Don't have an account? Register")
            }

        } else {
            // Logged In: Show User Info and Logout
            Text(
                text = "Welcome, ${vm.firstName} ${vm.lastName}!",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(bottom = 32.dp)
            )

            Button(
                onClick = { vm.logout() },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                enabled = !vm.isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                if (vm.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onError
                    )
                } else {
                    Text("Log Out")
                }
            }
        }
    }
}