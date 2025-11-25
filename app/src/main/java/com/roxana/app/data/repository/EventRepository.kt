package com.roxana.app.data.repository

import android.util.Log
import com.roxana.app.data.database.RealmConfig
import com.roxana.app.data.models.Event
import io.realm.kotlin.ext.query

class EventRepository {

    private val TAG = "EventRepository"
    private val realm = RealmConfig.getRealm()

    /**
     * Registra un nuevo evento.
     */
    suspend fun registrarEvento(
        userId: String,
        tipo: String,
        nivel: String = "",
        hr: Int = 0,
        movimiento: Float = 0.0f,
        latitud: Double = 0.0,
        longitud: Double = 0.0,
        precision: Float = 0.0f,
        notas: String = ""
    ): Boolean {
        return try {
            realm.write {
                val evento = Event(userId, tipo, nivel, hr).apply {
                    this.movimiento = movimiento
                    this.latitud = latitud
                    this.longitud = longitud
                    this.precision_ubicacion = precision
                    this.notas = notas
                }
                copyToRealm(evento)
                Log.d(TAG, "Evento registrado: $tipo")
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al registrar evento: ${e.message}", e)
            false
        }
    }

    /**
     * Obtiene eventos de un usuario.
     */
    fun obtenerEventos(userId: String, limite: Int = 50): List<Event> {
        return try {
            realm.query<Event>("id_usuario == $0 SORT(timestamp DESC) LIMIT($1)", userId, limite)
                .find()
        } catch (e: Exception) {
            Log.e(TAG, "Error al obtener eventos: ${e.message}", e)
            emptyList()
        }
    }

    /**
     * Obtiene eventos por tipo.
     */
    fun obtenerEventosPorTipo(userId: String, tipo: String): List<Event> {
        return try {
            realm.query<Event>(
                "id_usuario == $0 AND tipo == $1 SORT(timestamp DESC)",
                userId,
                tipo
            ).find()
        } catch (e: Exception) {
            Log.e(TAG, "Error al obtener eventos por tipo: ${e.message}", e)
            emptyList()
        }
    }

    /**
     * Marca un evento como resuelto.
     */
    suspend fun marcarEventoResuelto(eventId: String, nota: String = ""): Boolean {
        return try {
            realm.write {
                val evento = query<Event>("_id == $0",
                    org.mongodb.kbson.ObjectId(eventId)).first().find()

                if (evento != null) {
                    evento.marcarResuelto(nota)
                    Log.d(TAG, "Evento marcado como resuelto")
                    true
                } else {
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al marcar evento resuelto: ${e.message}", e)
            false
        }
    }
}