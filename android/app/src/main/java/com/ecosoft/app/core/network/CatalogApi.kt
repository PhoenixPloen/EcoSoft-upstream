package com.ecosoft.app.core.network

import com.ecosoft.app.core.network.dto.CategoryDto
import com.ecosoft.app.core.network.dto.StreamDto
import retrofit2.Response
import retrofit2.http.GET

/** `GET /v1/categories` and `GET /v1/streams` (D3 contract). */
interface CatalogApi {
    @GET("categories")
    suspend fun categories(): Response<List<CategoryDto>>

    @GET("streams")
    suspend fun streams(): Response<List<StreamDto>>
}
