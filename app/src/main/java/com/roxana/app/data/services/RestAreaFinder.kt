package com.roxana.app.data.services

import android.content.Context
import android.location.Location
import android.util.Log
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Helper para buscar áreas de descanso cercanas (gasolineras, estacionamientos, etc.)
 * usando Google Places API.
 * 
 * NOTA: Necesitas obtener una API Key de Google Cloud Console y agregarla
 * en el AndroidManifest.xml o aquí directamente.
 */
class RestAreaFinder(private val context: Context) {

    companion object {
        private const val TAG = "RestAreaFinder"
        // TODO: Reemplazar con tu API Key real de Google Places
        private const val PLACES_API_KEY = "TU_API_KEY_AQUI"
        private const val PLACES_API_URL = "https://maps.googleapis.com/maps/api/place/nearbysearch/json"
    }

    /**
     * Busca lugares de descanso cercanos a una ubicación
     * 
     * @param location Ubicación actual del conductor
     * @param radiusMeters Radio de búsqueda en metros (default: 5000m = 5km)
     * @return Lista de lugares de descanso encontrados
     */
    suspend fun findNearbyRestAreas(
        location: LatLng,
        radiusMeters: Int = 5000
    ): List<RestArea> {
        return withContext(Dispatchers.IO) {
            try {
                val places = mutableListOf<RestArea>()
                
                // Buscar diferentes tipos de lugares
                val types = listOf(
                    "gas_station",      // Gasolineras
                    "parking",          // Estacionamientos
                    "rest_stop",        // Áreas de descanso (si están disponibles)
                    "convenience_store" // Tiendas de conveniencia
                )
                
                types.forEach { type ->
                    val typePlaces = searchPlacesByType(location, radiusMeters, type)
                    places.addAll(typePlaces)
                }
                
                // Eliminar duplicados por nombre y ordenar por distancia
                places.distinctBy { it.name }
                    .sortedBy { it.distanceMeters }
                
            } catch (e: Exception) {
                Log.e(TAG, "Error buscando áreas de descanso", e)
                emptyList()
            }
        }
    }

    /**
     * Busca lugares de un tipo específico
     */
    private fun searchPlacesByType(
        location: LatLng,
        radius: Int,
        type: String
    ): List<RestArea> {
        val places = mutableListOf<RestArea>()
        
        try {
            val urlString = "$PLACES_API_URL?" +
                    "location=${location.latitude},${location.longitude}" +
                    "&radius=$radius" +
                    "&type=$type" +
                    "&key=$PLACES_API_KEY"
            
            val url = URL(urlString)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            
            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                val reader = BufferedReader(InputStreamReader(connection.inputStream))
                val response = reader.readText()
                reader.close()
                
                val jsonResponse = JSONObject(response)
                val results = jsonResponse.optJSONArray("results")
                
                results?.let {
                    for (i in 0 until it.length()) {
                        val place = it.getJSONObject(i)
                        val placeLocation = place.getJSONObject("geometry").getJSONObject("location")
                        
                        val placeLat = placeLocation.getDouble("lat")
                        val placeLng = placeLocation.getDouble("lng")
                        
                        // Calcular distancia
                        val distance = calculateDistance(
                            location.latitude,
                            location.longitude,
                            placeLat,
                            placeLng
                        )
                        
                        places.add(
                            RestArea(
                                name = place.getString("name"),
                                address = place.optString("vicinity", "Dirección no disponible"),
                                latitude = placeLat,
                                longitude = placeLng,
                                type = getSpanishType(type),
                                distanceMeters = distance.toInt(),
                                rating = place.optDouble("rating", 0.0).toFloat(),
                                isOpen = isPlaceOpen(place),
                                placeId = place.getString("place_id")
                            )
                        )
                    }
                }
            } else {
                Log.e(TAG, "Error en API Places: código $responseCode")
            }
            
            connection.disconnect()
            
        } catch (e: Exception) {
            Log.e(TAG, "Error en búsqueda de tipo $type", e)
        }
        
        return places
    }

    /**
     * Calcula la distancia entre dos puntos en metros usando la fórmula de Haversine
     */
    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6371000.0 // metros
        
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)
        
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        
        return earthRadius * c
    }

    /**
     * Determina si un lugar está abierto actualmente
     */
    private fun isPlaceOpen(place: JSONObject): Boolean {
        val openingHours = place.optJSONObject("opening_hours")
        return openingHours?.optBoolean("open_now", false) ?: false
    }

    /**
     * Traduce los tipos de lugar al español
     */
    private fun getSpanishType(type: String): String {
        return when (type) {
            "gas_station" -> "Gasolinera"
            "parking" -> "Estacionamiento"
            "rest_stop" -> "Área de Descanso"
            "convenience_store" -> "Tienda"
            else -> "Lugar de Descanso"
        }
    }

    /**
     * Obtiene la dirección de navegación a un lugar usando Google Maps
     */
    fun getNavigationIntent(restArea: RestArea): android.content.Intent {
        val uri = android.net.Uri.parse(
            "google.navigation:q=${restArea.latitude},${restArea.longitude}&mode=d"
        )
        return android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
        }
    }
}

/**
 * Clase de datos para representar un área de descanso
 */
data class RestArea(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val type: String,
    val distanceMeters: Int,
    val rating: Float,
    val isOpen: Boolean,
    val placeId: String
) {
    /**
     * Retorna la distancia formateada para mostrar en UI
     */
    fun getFormattedDistance(): String {
        return if (distanceMeters < 1000) {
            "$distanceMeters m"
        } else {
            val km = distanceMeters / 1000.0
            String.format("%.1f km", km)
        }
    }

    /**
     * Retorna el tiempo estimado de llegada en minutos (asumiendo 60 km/h)
     */
    fun getEstimatedMinutes(): Int {
        val km = distanceMeters / 1000.0
        return (km / 60.0 * 60).toInt().coerceAtLeast(1)
    }
}
