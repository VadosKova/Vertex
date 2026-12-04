package com.example.vertex.domain.repository

import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.MeasurementSpec

interface MeasurementSpecRepository {
    suspend fun getSpec(): ApiResult<MeasurementSpec>
}
