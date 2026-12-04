package com.example.vertex.data.measurements

import retrofit2.http.GET

interface MeasurementApi {
    @GET("measurements/spec/")
    suspend fun getSpec(): List<MeasurementFieldDto>
}
