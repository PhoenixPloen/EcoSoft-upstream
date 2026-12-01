package com.ecosoft.app.domain.model

/** Lifecycle of the local session (ADR-08). */
sealed interface SessionState {
    /** The persisted session is being read. */
    data object Unknown : SessionState

    /** There is a refresh token; [user] comes from the cached profile. */
    data class Authenticated(val user: User) : SessionState

    /** No usable session: show login. */
    data object Unauthenticated : SessionState
}
