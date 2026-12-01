package com.ecosoft.app.domain.validation

/**
 * Client-side mirror of the server's field policy (D2). The server remains the
 * authority; these validators only prevent obvious round trips and power the
 * live checklist in the register form.
 */
object FieldValidators {
    private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private const val MIN_PASSWORD = 10
    private const val MAX_PASSWORD = 128
    private const val MIN_DISPLAY_NAME = 2
    private const val MAX_DISPLAY_NAME = 80

    fun validateEmail(raw: String): String? = when {
        raw.isBlank() -> "Ingresa tu correo electrónico"
        !EMAIL_REGEX.matches(raw.trim()) -> "Ingresa un correo válido"
        else -> null
    }

    fun validatePassword(raw: String): String? = when {
        raw.length < MIN_PASSWORD -> "Debe tener al menos $MIN_PASSWORD caracteres"
        raw.length > MAX_PASSWORD -> "No puede superar $MAX_PASSWORD caracteres"
        !raw.any { it.isLetter() } -> "Incluye al menos una letra"
        !raw.any { it.isDigit() } -> "Incluye al menos un número"
        else -> null
    }

    fun validateDisplayName(raw: String): String? = when {
        raw.trim().length < MIN_DISPLAY_NAME -> "Ingresa tu nombre"
        raw.trim().length > MAX_DISPLAY_NAME -> "Máximo $MAX_DISPLAY_NAME caracteres"
        else -> null
    }

    fun validateConfirmation(password: String, confirm: String): String? =
        if (password == confirm) null else "Las contraseñas no coinciden"

    /** Live checklist for the register screen. */
    fun passwordChecklist(raw: String): PasswordChecks = PasswordChecks(
        longEnough = raw.length >= MIN_PASSWORD && raw.length <= MAX_PASSWORD,
        hasLetter = raw.any { it.isLetter() },
        hasDigit = raw.any { it.isDigit() },
    )
}

data class PasswordChecks(
    val longEnough: Boolean,
    val hasLetter: Boolean,
    val hasDigit: Boolean,
) {
    val allMet: Boolean get() = longEnough && hasLetter && hasDigit
}
