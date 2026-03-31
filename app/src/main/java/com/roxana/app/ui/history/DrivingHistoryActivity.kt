package com.roxana.app.ui.history

import com.roxana.app.R
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import com.roxana.app.ui.BaseActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.roxana.app.databinding.ActivityDrivingHistoryBinding
import com.roxana.app.ui.viewmodel.DrivingHistoryViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * Activity que muestra el historial de viajes del conductor.
 * Incluye estadísticas generales y lista de todos los viajes registrados.
 */
class DrivingHistoryActivity : BaseActivity() {

    private lateinit var binding: ActivityDrivingHistoryBinding
    private val viewModel: DrivingHistoryViewModel by viewModels()
    private lateinit var tripsAdapter: TripsAdapter
    private var currentUserId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDrivingHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        loadUserId()
        observeViewModel()
        setupListeners()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupRecyclerView() {
        tripsAdapter = TripsAdapter(
            onTripClick = { trip ->
                showTripReport(trip.tripId)
            },
            onDeleteClick = { trip ->
                confirmDeleteTrip(trip.tripId)
            }
        )

        binding.recyclerTrips.apply {
            layoutManager = LinearLayoutManager(this@DrivingHistoryActivity)
            adapter = tripsAdapter
        }
    }

    private fun loadUserId() {
        val prefs = getSharedPreferences("session", MODE_PRIVATE)
        currentUserId = prefs.getString("user_id", "") ?: ""

        if (currentUserId.isEmpty()) {
            Toast.makeText(this, getString(R.string.driving_error_invalid_session), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Cargar datos
        viewModel.loadTrips(currentUserId)
        viewModel.loadStats(currentUserId)
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.trips.collect { trips ->
                if (trips.isEmpty()) {
                    binding.recyclerTrips.visibility = View.GONE
                    binding.layoutEmpty.visibility = View.VISIBLE
                } else {
                    binding.recyclerTrips.visibility = View.VISIBLE
                    binding.layoutEmpty.visibility = View.GONE
                    tripsAdapter.submitList(trips)
                }
            }
        }

        lifecycleScope.launch {
            viewModel.stats.collect { stats ->
                stats?.let {
                    binding.tvTotalTrips.text = it.totalTrips.toString()
                    binding.tvTotalHours.text = String.format("%.1f", it.totalHours)
                    binding.tvTotalDistance.text = String.format("%.0f", it.totalDistanceKm)
                    binding.tvAvgScore.text = it.avgSafetyScore.toString()
                    
                    // Cambiar color según puntuación
                    binding.tvAvgScore.setTextColor(
                        when {
                            it.avgSafetyScore >= 80 -> getColor(android.R.color.holo_green_dark)
                            it.avgSafetyScore >= 60 -> getColor(android.R.color.holo_orange_dark)
                            else -> getColor(android.R.color.holo_red_dark)
                        }
                    )
                }
            }
        }
    }

    private fun setupListeners() {
        binding.fabExport.setOnClickListener {
            exportAllTrips()
        }
    }

    private fun showTripReport(tripId: String) {
        lifecycleScope.launch {
            val trips = viewModel.trips.value
            val trip = trips.find { it.tripId == tripId }
            
            trip?.let {
                val report = viewModel.generateTripReport(it)
                
                AlertDialog.Builder(this@DrivingHistoryActivity)
                    .setTitle(getString(R.string.driving_report_title))
                    .setMessage(report)
                    .setPositiveButton(getString(R.string.common_share)) { _, _ ->
                        shareReport(report)
                    }
                    .setNegativeButton(getString(R.string.common_close), null)
                    .show()
            }
        }
    }

    private fun confirmDeleteTrip(tripId: String) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.driving_delete_title))
            .setMessage(getString(R.string.driving_delete_message))
            .setPositiveButton(getString(R.string.common_delete)) { _, _ ->
                viewModel.deleteTrip(tripId)
                Toast.makeText(this, getString(R.string.driving_delete_success), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(getString(R.string.common_cancel), null)
            .show()
    }

    private fun exportAllTrips() {
        lifecycleScope.launch {
            val trips = viewModel.trips.value
            if (trips.isEmpty()) {
                Toast.makeText(
                    this@DrivingHistoryActivity,
                    getString(R.string.driving_export_empty),
                    Toast.LENGTH_SHORT
                ).show()
                return@launch
            }

            val allReports = buildString {
                appendLine(getString(R.string.driving_report_divider))
                appendLine(getString(R.string.driving_report_header))
                appendLine(getString(R.string.driving_report_divider))
                appendLine()
                appendLine(getString(R.string.driving_report_total_trips, trips.size))
                appendLine(
                    getString(
                        R.string.driving_report_generated,
                        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
                    )
                )
                appendLine()
                appendLine(getString(R.string.driving_report_divider))
                appendLine()

                trips.forEachIndexed { index, trip ->
                    appendLine(getString(R.string.driving_report_trip_label, index + 1))
                    appendLine(viewModel.generateTripReport(trip))
                    appendLine()
                }
            }

            shareReport(allReports)
        }
    }

    private fun shareReport(report: String) {
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, report)
            type = "text/plain"
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.driving_share_via)))
    }
}
