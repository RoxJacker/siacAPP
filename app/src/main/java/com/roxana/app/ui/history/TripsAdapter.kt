package com.roxana.app.ui.history

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.roxana.app.R
import com.roxana.app.database.models.DrivingTrip
import com.roxana.app.databinding.ItemTripBinding
import java.text.SimpleDateFormat
import java.util.*

/**
 * Adaptador para mostrar la lista de viajes en el RecyclerView
 */
class TripsAdapter(
    private val onTripClick: (DrivingTrip) -> Unit,
    private val onDeleteClick: (DrivingTrip) -> Unit
) : ListAdapter<DrivingTrip, TripsAdapter.TripViewHolder>(TripDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TripViewHolder {
        val binding = ItemTripBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TripViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TripViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TripViewHolder(
        private val binding: ItemTripBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(trip: DrivingTrip) {
            // Formatear fecha
            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            binding.tvTripDate.text = dateFormat.format(Date(trip.startTime))

            // Formatear duración
            binding.tvTripDuration.text = formatDuration(trip.duration)

            // Distancia
            binding.tvTripDistance.text = binding.root.context.getString(
                R.string.trip_distance_format,
                trip.distanceKm
            )

            // Puntuación de seguridad
            binding.tvTripScore.text = trip.safetyScore.toString()
            binding.tvTripScore.setTextColor(
                when {
                    trip.safetyScore >= 80 -> binding.root.context.getColor(android.R.color.holo_green_dark)
                    trip.safetyScore >= 60 -> binding.root.context.getColor(android.R.color.holo_orange_dark)
                    else -> binding.root.context.getColor(android.R.color.holo_red_dark)
                }
            )

            // BPM promedio
            binding.tvAvgHeartRate.text = binding.root.context.getString(
                R.string.trip_avg_hr_format,
                trip.avgHeartRate
            )

            // BPM máximo/mínimo
            binding.tvMaxHeartRate.text = "Max: ${trip.maxHeartRate}"
            binding.tvMinHeartRate.text = "Min: ${trip.minHeartRate}"

            // Estado del viaje
            binding.tvTripStatus.text = "Estado: ${when(trip.tripStatus) {
                "completed" -> "Completado"
                "in_progress" -> "En progreso"
                "interrupted" -> "Interrumpido"
                else -> trip.tripStatus
            }}"

            // Mostrar ícono si hubo llamada de emergencia
            if (trip.emergencyCalled) {
                binding.ivEmergencyCall.visibility = android.view.View.VISIBLE
            } else {
                binding.ivEmergencyCall.visibility = android.view.View.GONE
            }

            // Alertas de fatiga
            val alertText = when {
                trip.fatigueAlertsCount == 0 -> binding.root.context.getString(R.string.trip_alerts_none)
                trip.criticalFatigueCount > 0 -> binding.root.context.getString(
                    R.string.trip_alerts_critical_format,
                    trip.fatigueAlertsCount,
                    trip.criticalFatigueCount
                )
                else -> binding.root.context.getString(R.string.trip_alerts_format, trip.fatigueAlertsCount)
            }
            binding.tvFatigueAlerts.text = alertText

            // Click listeners
            binding.btnViewReport.setOnClickListener {
                onTripClick(trip)
            }

            binding.btnDelete.setOnClickListener {
                onDeleteClick(trip)
            }

            binding.root.setOnClickListener {
                onTripClick(trip)
            }
        }

        private fun formatDuration(millis: Long): String {
            val seconds = (millis / 1000) % 60
            val minutes = (millis / (1000 * 60)) % 60
            val hours = millis / (1000 * 60 * 60)

            return when {
                hours > 0 -> binding.root.context.getString(R.string.trip_duration_hours_minutes, hours, minutes)
                minutes > 0 -> binding.root.context.getString(R.string.trip_duration_minutes, minutes)
                else -> binding.root.context.getString(R.string.trip_duration_seconds, seconds)
            }
        }
    }

    private class TripDiffCallback : DiffUtil.ItemCallback<DrivingTrip>() {
        override fun areItemsTheSame(oldItem: DrivingTrip, newItem: DrivingTrip): Boolean {
            return oldItem.tripId == newItem.tripId
        }

        override fun areContentsTheSame(oldItem: DrivingTrip, newItem: DrivingTrip): Boolean {
            return oldItem.tripId == newItem.tripId &&
                    oldItem.safetyScore == newItem.safetyScore &&
                    oldItem.tripStatus == newItem.tripStatus
        }
    }
}
