package com.roxana.app.ui.map

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.widget.AutocompleteSupportFragment
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.widget.listener.PlaceSelectionListener
import com.google.android.libraries.places.api.net.PlacesClient
import com.google.android.gms.common.api.Status
import com.roxana.app.BuildConfig
import com.roxana.app.R
import com.roxana.app.databinding.FragmentMapBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.*

class MapFragment : Fragment(), OnMapReadyCallback {
    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var googleMap: GoogleMap? = null
    private var currentLatLng: LatLng? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity())
        val mapFragment = childFragmentManager.findFragmentById(R.id.mapFragmentContainer) as SupportMapFragment
        mapFragment.getMapAsync(this)

        // Inicializar Places si no está inicializado
        if (!Places.isInitialized()) {
            Places.initialize(requireContext().applicationContext, BuildConfig.MAPS_API_KEY)
        }
        val placesClient: PlacesClient = Places.createClient(requireContext())


        binding.btnRefreshLocation.setOnClickListener { getCurrentLocation() }
        // El botón de buscar ruta ya no es necesario, puedes eliminarlo del layout si no lo usas
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        getCurrentLocation()
    }

    private fun getCurrentLocation() {
        if (!isAdded || _binding == null) return

        if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(requireActivity(), arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 100)
            return
        }
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            val safeBinding = _binding ?: return@addOnSuccessListener
            if (!isAdded) return@addOnSuccessListener
            if (location != null) {
                val latLng = LatLng(location.latitude, location.longitude)
                currentLatLng = latLng
                safeBinding.tvLatitud.text = getString(R.string.map_lat_placeholder, location.latitude)
                safeBinding.tvLongitud.text = getString(R.string.map_lng_placeholder, location.longitude)
                googleMap?.clear()
                googleMap?.addMarker(MarkerOptions().position(latLng).title("Tu ubicación actual").icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)))
                googleMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f))
            } else {
                context?.let {
                    Toast.makeText(it, "No se pudo obtener la ubicación", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }


    private fun drawRouteToDestination(destLatLng: LatLng) {
        val start = currentLatLng ?: return
        val safeContext = context ?: return
        googleMap?.clear()
        googleMap?.addMarker(MarkerOptions().position(start).title("Tu ubicación actual").icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)))
        googleMap?.addMarker(MarkerOptions().position(destLatLng).title("Destino"))
        // Aquí deberías llamar a la Directions API de Google para obtener la ruta real
        // Por simplicidad, solo dibujamos una línea recta
        val polyline = googleMap?.addPolyline(
            com.google.android.gms.maps.model.PolylineOptions()
                .add(start, destLatLng)
                .color(ContextCompat.getColor(safeContext, R.color.primary))
                .width(8f)
        )
        googleMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(start, 13f))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
