package com.roxana.app.ui.dashboard.fragments

import com.roxana.app.R
import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.tasks.CancellationTokenSource
import com.roxana.app.databinding.FragmentMapBinding
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.lifecycleScope
import com.roxana.app.BuildConfig

import com.roxana.app.network.DirectionsApiService
import com.google.maps.android.PolyUtil
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

import com.roxana.app.ui.animation.playScreenEnterAnimation

class MapFragment : Fragment() {
        // Places API client and adapter for suggestions
        private lateinit var placesClient: com.google.android.libraries.places.api.net.PlacesClient
    // Variable para almacenar el destino seleccionado
    private var destLatLng: LatLng? = null

    private var _binding: FragmentMapBinding? = null
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var googleMap: GoogleMap? = null
    private var currentMarker: Marker? = null
    private var lastLocation: Location? = null
    private var destinationMarker: Marker? = null
    private val directionsApiKey: String by lazy { BuildConfig.MAPS_API_KEY }
    private val directionsApi: DirectionsApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://maps.googleapis.com/maps/api/directions/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DirectionsApiService::class.java)
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentLocation()
        } else {
            showLocationUnavailable()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val binding = FragmentMapBinding.inflate(inflater, container, false)
        _binding = binding
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding?.root?.playScreenEnterAnimation()

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireContext())
        setupMap()

        _binding?.btnRefreshLocation?.setOnClickListener { ensureLocationPermissionAndFetch() }



        // Inicializar Places solo si no está inicializado
        if (!com.google.android.libraries.places.api.Places.isInitialized()) {
            com.google.android.libraries.places.api.Places.initialize(requireContext().applicationContext, BuildConfig.MAPS_API_KEY)
        }
        placesClient = com.google.android.libraries.places.api.Places.createClient(requireContext())


        ensureLocationPermissionAndFetch()
    }
    // Query Places API for autocomplete suggestions

    private fun searchAndDrawRoute() {
        val start = lastLocation?.let { LatLng(it.latitude, it.longitude) }
        val dest = destLatLng
        if (start == null) {
            showToast("Ubicación actual no disponible")
            return
        }
        if (dest == null) {
            showToast("Selecciona el destino usando el autocompletado")
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val originStr = "${start.latitude},${start.longitude}"
                val destStr = "${dest.latitude},${dest.longitude}"
                val response = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    directionsApi.getRoute(originStr, destStr, directionsApiKey)
                }
                if (!isAdded || _binding == null) return@launch
                if (response.isSuccessful) {
                    val body = response.body()
                    val polyline = body?.routes?.firstOrNull()?.overview_polyline?.points
                    if (!polyline.isNullOrEmpty()) {
                        val routePoints = PolyUtil.decode(polyline)
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            drawRoutePolyline(routePoints, start, dest)
                        }
                    } else {
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            showToast("No se pudo obtener la ruta")
                        }
                    }
                } else {
                    withContext(kotlinx.coroutines.Dispatchers.Main) {
                        showToast("Error Directions API: ${response.code()}")
                    }
                }
            } catch (e: Exception) {
                if (!isAdded || _binding == null) return@launch
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    showToast("Error al buscar la ubicación o ruta")
                }
            }
        }
    }

    private fun drawRoutePolyline(routePoints: List<com.google.android.gms.maps.model.LatLng>, start: com.google.android.gms.maps.model.LatLng, destLatLng: com.google.android.gms.maps.model.LatLng) {
        val map = googleMap ?: return
        val safeContext = context ?: return
        map.clear()
        currentMarker = map.addMarker(
            com.google.android.gms.maps.model.MarkerOptions()
                .position(start)
                .title(getString(R.string.map_marker_title))
        )
        destinationMarker = map.addMarker(
            com.google.android.gms.maps.model.MarkerOptions()
                .position(destLatLng)
                .title("Destino")
        )
        map.addPolyline(
            com.google.android.gms.maps.model.PolylineOptions()
                .addAll(routePoints)
                .color(androidx.core.content.ContextCompat.getColor(safeContext, R.color.primary))
                .width(8f)
        )
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(start, 13f))
    }

    private fun showToast(msg: String) {
        context?.let { android.widget.Toast.makeText(it, msg, android.widget.Toast.LENGTH_SHORT).show() }
    }

    private fun setupMap() {
        val binding = _binding ?: return
        val mapFragment = childFragmentManager
            .findFragmentById(binding.mapFragmentContainer.id) as? SupportMapFragment
            ?: SupportMapFragment.newInstance().also { fragment ->
                childFragmentManager
                    .beginTransaction()
                    .replace(binding.mapFragmentContainer.id, fragment)
                    .commit()
            }

        mapFragment.getMapAsync { map ->
            googleMap = map
            map.uiSettings.isZoomControlsEnabled = true
            map.uiSettings.isMyLocationButtonEnabled = false
            updateMapMyLocationState()

            lastLocation?.let { updateMapLocation(it) }
        }
    }


    private fun ensureLocationPermissionAndFetch() {
        if (hasLocationPermission()) {
            fetchCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun fetchCurrentLocation() {
        if (!hasLocationPermission()) {
            showLocationUnavailable()
            return
        }

        val binding = _binding ?: return
        if (!isAdded) return
        binding.btnRefreshLocation.isEnabled = false

        val tokenSource = CancellationTokenSource()
        fusedLocationClient
            .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
            .addOnSuccessListener { location ->
                if (!isAdded || _binding == null) return@addOnSuccessListener
                if (location != null) {
                    lastLocation = location
                    updateLocationUi(location)
                    updateMapLocation(location)
                } else {
                    showLocationUnavailable()
                }
            }
            .addOnFailureListener {
                if (!isAdded || _binding == null) return@addOnFailureListener
                showLocationUnavailable()
            }
            .addOnCompleteListener {
                val safeBinding = _binding ?: return@addOnCompleteListener
                if (!isAdded) return@addOnCompleteListener
                safeBinding.btnRefreshLocation.isEnabled = true
            }
    }

    private fun updateLocationUi(location: Location) {
        val lat = String.format(Locale.US, "%.5f", location.latitude)
        val lng = String.format(Locale.US, "%.5f", location.longitude)
        val safeBinding = _binding ?: return
        safeBinding.tvLatitud.text = getString(R.string.map_lat_value, lat)
        safeBinding.tvLongitud.text = getString(R.string.map_lng_value, lng)
    }

    private fun updateMapLocation(location: Location) {
        val map = googleMap ?: return
        val position = LatLng(location.latitude, location.longitude)
        currentMarker?.remove()
        currentMarker = map.addMarker(
            MarkerOptions()
                .position(position)
                .title(getString(R.string.map_marker_title))
        )
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(position, 16f))
        updateMapMyLocationState()
    }

    private fun updateMapMyLocationState() {
        val map = googleMap ?: return
        map.isMyLocationEnabled = hasLocationPermission()
    }

    private fun showLocationUnavailable() {
        val safeBinding = _binding ?: return
        safeBinding.tvLatitud.text = getString(R.string.map_lat_placeholder)
        safeBinding.tvLongitud.text = getString(R.string.map_lng_placeholder)
        updateMapMyLocationState()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}