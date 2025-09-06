package com.atharva.trafficviolationapp.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.atharva.trafficviolationapp.ui.theme.MobileTrafficViolationAppTheme
import com.atharva.trafficviolationapp.utils.FirebaseHelper
import kotlinx.coroutines.launch

class AuthActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // If already logged in, skip to main
        FirebaseHelper.getCurrentUser()?.let {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        setContent {
            MobileTrafficViolationAppTheme {
                AuthScreen(
                    onAuthed = {
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthScreen(onAuthed: () -> Unit) {
    var isLogin by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isLogin) "Login" else "Register", color = MaterialTheme.colorScheme.onPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary)
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isLogin) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), // ✅
                modifier = Modifier.fillMaxWidth()
            )


            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))

            Button(
                enabled = !loading,
                onClick = {
                    scope.launch {
                        loading = true
                        val ok = try {
                            if (isLogin) {
                                FirebaseHelper.loginUser(email.trim(), password.trim())
                            } else {
                                FirebaseHelper.registerUser(
                                    email.trim(),
                                    password.trim(),
                                    name.trim(),
                                    role = "regular user" // ✅ default
                                )
                            }
                        } catch (e: Exception) {
                            snackbar.showSnackbar(e.message ?: "Authentication failed")
                            false
                        }
                        loading = false
                        if (ok) onAuthed()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (loading) "Please wait…" else if (isLogin) "Login" else "Register")
            }

            TextButton(onClick = { isLogin = !isLogin }) {
                Text(if (isLogin) "Create an account" else "Have an account? Login")
            }
        }
    }
}
