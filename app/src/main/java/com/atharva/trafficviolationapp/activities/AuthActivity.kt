package com.atharva.trafficviolationapp.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.atharva.trafficviolationapp.ui.theme.MobileTrafficViolationAppTheme
import com.atharva.trafficviolationapp.utils.FirebaseHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class AuthActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ✅ If already logged in, redirect accordingly
        FirebaseHelper.getCurrentUser()?.let { user ->
            FirebaseHelper.getUserRole(user.uid) { role ->
                if (role == "admin") startActivity(Intent(this, AdminActivity::class.java))
                else startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
            return
        }

        setContent {
            MobileTrafficViolationAppTheme {
                AuthScreen { role ->
                    if (role == "admin") startActivity(Intent(this, AdminActivity::class.java))
                    else startActivity(Intent(this, MainActivity::class.java))
                    finish()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthScreen(onAuthed: (String) -> Unit) {
    var isLogin by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    val icon = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(icon, contentDescription = if (passwordVisible) "Hide password" else "Show password")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))

            Button(
                enabled = !loading,
                onClick = {
                    scope.launch {
                        loading = true
                        try {
                            val ok = if (isLogin) {
                                // ✅ Login
                                FirebaseHelper.loginUser(email.trim(), password.trim())
                                    .also { success ->
                                        if (success) {
                                            val uid = FirebaseAuth.getInstance().currentUser?.uid
                                            uid?.let {
                                                val db = FirebaseFirestore.getInstance()
                                                db.collection("users").document(uid).get()
                                                    .addOnSuccessListener { doc ->
                                                        if (!doc.exists()) {
                                                            db.collection("users").document(uid).set(
                                                                mapOf(
                                                                    "name" to (FirebaseAuth.getInstance().currentUser?.displayName ?: name),
                                                                    "email" to email.trim(),
                                                                    "role" to "user"
                                                                )
                                                            )
                                                        }
                                                    }
                                            }
                                        }
                                    }
                            } else {
                                // ✅ Register
                                FirebaseHelper.registerUser(
                                    email.trim(),
                                    password.trim(),
                                    name.trim(),
                                    role = "user"
                                )
                            }

                            if (ok) {
                                FirebaseHelper.getCurrentUser()?.let { user ->
                                    FirebaseHelper.getUserRole(user.uid) { role ->
                                        val safeRole = role ?: "user" // fallback if role is null
                                        scope.launch {
                                            snackbar.showSnackbar("✅ Welcome, $safeRole!")
                                            onAuthed(safeRole)
                                        }
                                    }
                                }

                        } else {
                                snackbar.showSnackbar("❌ Authentication failed")
                            }
                        } catch (e: Exception) {
                            snackbar.showSnackbar(e.message ?: "❌ Authentication failed")
                        } finally {
                            loading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when {
                        loading -> "Please wait…"
                        isLogin -> "Login"
                        else -> "Register"
                    }
                )
            }

            Spacer(Modifier.height(8.dp))

            TextButton(onClick = { isLogin = !isLogin }) {
                Text(if (isLogin) "Create an account" else "Have an account? Login")
            }
        }
    }
}
