package com.example.returna.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Image
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import com.example.returna.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.font.FontWeight
import com.example.returna.ui.components.FieldShape
import com.example.returna.ui.components.ReturnaToggle
import com.example.returna.ui.components.returnaFieldColors
import com.example.returna.viewmodel.AuthUiState
import com.example.returna.viewmodel.ReturnaViewModel

private enum class AuthMode(val label: String) { SIGN_IN("Sign in"), SIGN_UP("Create account") }

/** Sign in or create a Supabase account. Navigation to Home happens automatically once signed in. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(viewModel: ReturnaViewModel) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(AuthMode.SIGN_IN) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var triedSubmit by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val loading = authState == AuthUiState.Loading
    val nameError = triedSubmit && mode == AuthMode.SIGN_UP && name.isBlank()
    val emailError = triedSubmit && !email.trim().matches(EMAIL_PATTERN)
    val passwordError = triedSubmit && password.length < 6

    val submit = {
        triedSubmit = true
        focusManager.clearFocus()
        val valid = email.trim().matches(EMAIL_PATTERN) && password.length >= 6 &&
            (mode == AuthMode.SIGN_IN || name.isNotBlank())
        if (valid) {
            if (mode == AuthMode.SIGN_IN) viewModel.signIn(email, password)
            else viewModel.signUp(name, email, password)
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            AuthHeader()

            if (!viewModel.isConfigured) SetupNeededCard()

            ReturnaToggle(
                options = AuthMode.entries.map { it.label },
                selectedIndex = mode.ordinal,
                onSelect = {
                    mode = AuthMode.entries[it]
                    triedSubmit = false
                    viewModel.clearAuthMessage()
                }
            )

            AnimatedVisibility(visible = mode == AuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Your name") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text("Please enter your name") }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = FieldShape,
                    colors = returnaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                placeholder = { Text("you@school.edu") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                isError = emailError,
                supportingText = if (emailError) {
                    { Text("Please enter a valid email") }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                shape = FieldShape,
                colors = returnaFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            PasswordField(
                value = password,
                onValueChange = { password = it },
                isError = passwordError,
                onDone = submit
            )

            AuthMessage(authState)

            Button(
                onClick = submit,
                enabled = !loading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(mode.label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

@Composable
private fun AuthHeader() {
    // Returna logo (vector exported from the "Returna Brand" Figma file)
    Image(
        painter = painterResource(R.drawable.ic_returna_mark),
        contentDescription = "Returna logo",
        modifier = Modifier.size(96.dp)
    )
    Text("Welcome to Returna", style = MaterialTheme.typography.headlineSmall)
    Text(
        text = "Sign in to post lost and found items and chat with other students.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    onDone: () -> Unit
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("Password") },
        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) "Hide password" else "Show password"
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        isError = isError,
        supportingText = if (isError) {
            { Text("At least 6 characters") }
        } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        shape = FieldShape,
        colors = returnaFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun AuthMessage(state: AuthUiState) {
    when (state) {
        is AuthUiState.Error -> MessageCard(
            icon = Icons.Filled.Warning,
            text = state.message,
            isError = true
        )
        is AuthUiState.CheckEmail -> MessageCard(
            icon = Icons.Filled.MarkEmailRead,
            text = "Account created! We sent a confirmation link to ${state.email}. Open it, then come back and sign in.",
            isError = false
        )
        else -> Unit
    }
}

@Composable
private fun MessageCard(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, isError: Boolean) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
            contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Shown when the Supabase keys haven't been added to local.properties yet. */
@Composable
private fun SetupNeededCard() {
    MessageCard(
        icon = Icons.Filled.Warning,
        text = "Supabase isn't connected yet. Add SUPABASE_URL and SUPABASE_ANON_KEY to local.properties, then rebuild the app.",
        isError = true
    )
}
