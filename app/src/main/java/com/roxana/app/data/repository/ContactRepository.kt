package com.roxana.app.data.repository

import android.util.Log
import com.roxana.app.data.database.RealmConfig
import com.roxana.app.data.models.EmergencyContact
import io.realm.kotlin.ext.query

class ContactRepository {

    private val TAG = "ContactRepository"
    private val realm = RealmConfig.getRealm()

    /**
     * Obtiene todos los contactos de un usuario.
     */
    fun obtenerContactos(userId: String): List<EmergencyContact> {
        return try {
            realm.query<EmergencyContact>("id_usuario == $0", userId).find()
        } catch (e: Exception) {
            Log.e(TAG, "Error al obtener contactos: ${e.message}", e)
            emptyList()
        }
    }

    /**
     * Obtiene el contacto principal.
     */
    fun obtenerContactoPrincipal(userId: String): EmergencyContact? {
        return try {
            realm.query<EmergencyContact>("id_usuario == $0 AND es_principal == true", userId)
                .first()
                .find()
        } catch (e: Exception) {
            Log.e(TAG, "Error al obtener contacto principal: ${e.message}", e)
            null
        }
    }

    /**
     * Agrega un nuevo contacto de emergencia.
     */
    suspend fun agregarContacto(
        userId: String,
        nombre: String,
        telefono: String,
        relacion: String,
        email: String,
        esPrincipal: Boolean = false
    ): Boolean {
        return try {
            realm.write {
                // Si es principal, quitar ese flag de los demás
                if (esPrincipal) {
                    val contactosAnteriores = query<EmergencyContact>(
                        "id_usuario == $0 AND es_principal == true", userId
                    ).find()
                    contactosAnteriores.forEach { it.es_principal = false }
                }

                val contacto = EmergencyContact(userId, nombre, telefono, relacion, email, esPrincipal)
                copyToRealm(contacto)

                Log.d(TAG, "Contacto agregado: $nombre")
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al agregar contacto: ${e.message}", e)
            false
        }
    }

    /**
     * Actualiza un contacto existente.
     */
    suspend fun actualizarContacto(
        contactId: String,
        nombre: String? = null,
        telefono: String? = null,
        relacion: String? = null,
        email: String? = null,
        esPrincipal: Boolean? = null
    ): Boolean {
        return try {
            realm.write {
                val contacto = query<EmergencyContact>("_id == $0",
                    org.mongodb.kbson.ObjectId(contactId)).first().find()

                if (contacto != null) {
                    // Si se marca como principal, quitar flag de los demás
                    if (esPrincipal == true) {
                        val otros = query<EmergencyContact>(
                            "id_usuario == $0 AND es_principal == true AND _id != $1",
                            contacto.id_usuario,
                            org.mongodb.kbson.ObjectId(contactId)
                        ).find()
                        otros.forEach { it.es_principal = false }
                    }

                    nombre?.let { contacto.nombre = it }
                    telefono?.let { contacto.telefono = it }
                    relacion?.let { contacto.relacion = it }
                    email?.let { contacto.email = it }
                    esPrincipal?.let { contacto.es_principal = it }

                    Log.d(TAG, "Contacto actualizado")
                    true
                } else {
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al actualizar contacto: ${e.message}", e)
            false
        }
    }

    /**
     * Elimina un contacto.
     */
    suspend fun eliminarContacto(contactId: String): Boolean {
        return try {
            realm.write {
                val contacto = query<EmergencyContact>("_id == $0",
                    org.mongodb.kbson.ObjectId(contactId)).first().find()

                if (contacto != null) {
                    delete(contacto)
                    Log.d(TAG, "Contacto eliminado")
                    true
                } else {
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al eliminar contacto: ${e.message}", e)
            false
        }
    }
}