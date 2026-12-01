package com.ecosoft.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ecosoft.app.R
import com.ecosoft.app.core.designsystem.component.EcoPrimaryButton
import com.ecosoft.app.core.designsystem.component.EcoTextAction
import com.ecosoft.app.core.designsystem.component.EcoTextField
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoTheme
import com.ecosoft.app.core.designsystem.theme.EcoType

/**
 * Registro (D2-T10): nombre, correo, contraseña con checklist en vivo,
 * confirmación y consentimiento. Al éxito navega directo al shell de ciudadano.
 */
@Composable
fun RegisterScreen(
    onBackToLogin: () -> Unit,
    onOpenPrivacy: () -> Unit,
    viewModel: RegisterViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(state.generalError) {
        state.generalError?.let {
            snackbar.showSnackbar(it)
            viewModel.dismissGeneralError()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = EcoSpacing.page, vertical = EcoSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Crear cuenta",
                style = EcoType.headlineLg,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(EcoSpacing.sm))
            Text(
                text = "Tu reporte ayuda a mantener la ciudad limpia.",
                style = EcoType.bodyMd,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(EcoSpacing.section))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                EcoTextField(
                    value = state.displayName,
                    onValueChange = viewModel::onDisplayNameChange,
                    label = "Nombre",
                    isError = state.displayNameError != null,
                    errorMessage = state.displayNameError,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                EcoTextField(
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    label = "Correo electrónico",
                    isError = state.emailError != null,
                    errorMessage = state.emailError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                EcoTextField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = "Contraseña",
                    isError = state.passwordError != null && state.password.isNotEmpty(),
                    errorMessage = state.passwordError,
                    visualTransformation = if (state.passwordVisible) {
                        androidx.compose.ui.text.input.VisualTransformation.None
                    } else {
                        androidx.compose.ui.text.input.PasswordVisualTransformation()
                    },
                    trailingIcon = if (state.passwordVisible) EcoIcons.Visibility else EcoIcons.VisibilityOff,
                    trailingIconDescription = if (state.passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                    onTrailingIconClick = viewModel::onTogglePasswordVisibility,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                PasswordChecklist(state.checklist)
                EcoTextField(
                    value = state.confirm,
                    onValueChange = viewModel::onConfirmChange,
                    label = "Confirmar contraseña",
                    isError = state.confirmError != null,
                    errorMessage = state.confirmError,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            keyboard?.hide()
                            viewModel.submit()
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { role = Role.Checkbox },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = state.acceptedPrivacy,
                        onCheckedChange = { viewModel.onAcceptPrivacy(it) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.primary,
                            uncheckedColor = MaterialTheme.colorScheme.outline,
                        ),
                    )
                    Text(
                        text = "Acepto la política de privacidad",
                        style = EcoType.bodySm,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                EcoTextAction(
                    text = "Leer la política de privacidad",
                    onClick = onOpenPrivacy,
                )

                EcoPrimaryButton(
                    text = "Crear cuenta",
                    onClick = {
                        keyboard?.hide()
                        viewModel.submit()
                    },
                    loading = state.loading,
                    enabled = state.acceptedPrivacy,
                    fullWidth = true,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    EcoTextAction(text = "Ya tengo cuenta", onClick = onBackToLogin)
                }
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
        )
    }
}

@Composable
private fun PasswordChecklist(checks: com.ecosoft.app.domain.validation.PasswordChecks) {
    val successColor = EcoTheme.colors.success
    val pendingColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EcoSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        CheckRow("Al menos 10 caracteres", checks.longEnough, successColor, pendingColor)
        CheckRow("Una letra", checks.hasLetter, successColor, pendingColor)
        CheckRow("Un número", checks.hasDigit, successColor, pendingColor)
    }
}

@Composable
private fun CheckRow(label: String, met: Boolean, metColor: Color, pendingColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (met) EcoIcons.CheckCircle else EcoIcons.Check,
            contentDescription = if (met) "Cumplido" else "Pendiente",
            tint = if (met) metColor else pendingColor,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = label,
            style = EcoType.bodySm,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
