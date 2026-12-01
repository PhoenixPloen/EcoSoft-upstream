package com.ecosoft.app.domain.repository

import com.ecosoft.app.domain.model.CreatedReport
import com.ecosoft.app.domain.model.ReportDraft

/** Result of submitting a draft, mapped to D4's UI states. */
sealed interface SubmitOutcome {
    data class Created(val report: CreatedReport) : SubmitOutcome

    /** Retryable: no network / timeout / 5xx; the draft stays QUEUED. */
    data class Queued(val message: String) : SubmitOutcome

    /** The server rejected a field (422/image); fix it before retrying. */
    data class NeedsReview(val message: String) : SubmitOutcome

    /** Session is gone (401 after refresh, 403): pause the queue and ask login. */
    data class AuthRequired(val message: String) : SubmitOutcome

    /** Non-retryable (unexpected contract); surfaced with retry anyway. */
    data class Failed(val message: String) : SubmitOutcome
}

interface ReportRepository {
    /**
     * Presign → PUT → POST /reports. Reuses `draft.clientUuid`, so retries are
     * idempotent on the server.
     */
    suspend fun submit(draft: ReportDraft): SubmitOutcome
}
