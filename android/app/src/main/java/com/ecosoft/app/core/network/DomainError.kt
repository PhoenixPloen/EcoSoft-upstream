package com.ecosoft.app.core.network

/**
 * Client-side view of an error. It is an [Exception] so repositories can throw
 * it through `runCatching` boundaries. API problem codes are kept so screens
 * can react to the stable codes documented in the OpenAPI contract.
 */
sealed class DomainError(message: String?) : Exception(message ?: "") {

    /** Device has no usable network. */
    data object Network : DomainError("Sin conexión")

    /** The request timed out. */
    data object Timeout : DomainError("Tiempo de espera agotado")

    /** 5xx or malformed success payload. */
    data class Server(val status: Int, val detail: String?) :
        DomainError(detail ?: "Error del servidor ($status)")

    /** Expected 4xx from the API with a stable problem code. */
    data class Api(val code: String, val detail: String?) :
        DomainError(detail ?: code) {

        val isInvalidCredentials: Boolean get() = code == "INVALID_CREDENTIALS"
        val isAccountLinkRequired: Boolean get() = code == "ACCOUNT_LINK_REQUIRED"
        val isEmailTaken: Boolean get() = code == "EMAIL_TAKEN"
        val isSessionExpired: Boolean
            get() = code == "SESSION_EXPIRED" || code == "TOKEN_REUSED" ||
                code == "INVALID_REFRESH_TOKEN"
    }

    /** Anything unexpected (bug, parser crash, non-JSON body). */
    data class Unexpected(val error: Throwable) :
        DomainError(error.message ?: "Algo salió mal") {
        override val cause: Throwable get() = error
    }
}
