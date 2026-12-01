package com.ecosoft.app.domain.repository

import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.domain.model.User

/**
 * Contract for identity operations. Implementations persist the returned
 * session through the SessionManager and never expose raw tokens.
 */
interface AuthRepository {
    /** @throws DomainError on any failure. */
    suspend fun register(email: String, password: String, displayName: String): User

    /** @throws DomainError on any failure. */
    suspend fun login(email: String, password: String): User

    /** @throws DomainError on any failure. */
    suspend fun loginWithGoogle(idToken: String): User

    /** Best effort: clears the local session even when the API call fails. */
    suspend fun logout()

    /** Refreshes the cached profile; returns the fresh user. */
    suspend fun me(): User

    suspend fun updateDisplayName(displayName: String): User

    /** Privacy deletion: revokes sessions server-side and clears the local one. */
    suspend fun deleteAccount()
}
