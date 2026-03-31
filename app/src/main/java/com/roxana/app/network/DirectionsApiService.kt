package com.roxana.app.network

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

// Modelo de respuesta simplificado para la Directions API
// Puedes expandirlo según la respuesta real de Google

data class DirectionsResponse(
    val routes: List<Route>
) {
    data class Route(
        val overview_polyline: OverviewPolyline
    ) {
        data class OverviewPolyline(val points: String)
    }
}

interface DirectionsApiService {
    @GET("json")
    suspend fun getRoute(
        @Query("origin") origin: String,
        @Query("destination") destination: String,
        @Query("key") apiKey: String
    ): Response<DirectionsResponse>
}
