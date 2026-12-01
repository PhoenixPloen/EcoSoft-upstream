package com.ecosoft.app.domain.model

/** Result of the on-device image pipeline (D4-T2). */
data class CapturedImage(
    val filePath: String,
    val thumbPath: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
)
