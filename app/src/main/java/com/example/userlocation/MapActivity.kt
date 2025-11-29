package com.example.userlocation

import android.Manifest
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.userlocation.databinding.ActivityMapBinding
import com.google.android.gms.maps.*
import com.google.android.gms.maps.model.*
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import io.realm.kotlin.ext.query
import io.realm.kotlin.query.Sort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class MapActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivityMapBinding
    private lateinit var m_map: GoogleMap
    private lateinit var realm: Realm
    private var current_user_id: String = ""
    private val markers = mutableListOf<Marker>()
    private val handler = Handler(Looper.getMainLooper())
    private var playback_runnable: Runnable? = null
    private var location_history = listOf<LocationData>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMapBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val config = RealmConfiguration.create(
            schema = setOf(User::class, LocationData::class)
        )
        realm = Realm.open(config)
        current_user_id = intent.getStringExtra("USER_ID") ?: ""

        val map_fragment = supportFragmentManager
            .findFragmentById(R.id.map) as? SupportMapFragment
        map_fragment?.getMapAsync(this)

        binding.btnPlayback.setOnClickListener { start_playback() }
        binding.btnStop.setOnClickListener { stop_playback() }
    }

    override fun onMapReady(google_map: GoogleMap) {
        m_map = google_map
        m_map.uiSettings.isZoomControlsEnabled = true

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            m_map.isMyLocationEnabled = true
        }

        load_and_show_locations()
    }

    private fun load_and_show_locations() {
        CoroutineScope(Dispatchers.IO).launch {
            val locations = realm.query<LocationData>("userId == $0", current_user_id)
                .sort("timestamp", Sort.ASCENDING)
                .find()

            withContext(Dispatchers.Main) {
                location_history = locations
                show_all_locations(locations)
            }
        }
    }

    private fun show_all_locations(locations: List<LocationData>) {
        markers.forEach { it.remove() }
        markers.clear()

        locations.forEach { location ->
            val marker = m_map.addMarker(
                MarkerOptions()
                    .position(LatLng(location.latitude, location.longitude))
                    .title("Location")
                    .snippet(format_time(location.timestamp))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE))
            )
            marker?.tag = location.id
            markers.add(marker!!)
        }

        if (locations.isNotEmpty()) {
            m_map.moveCamera(
                CameraUpdateFactory.newLatLngBounds(
                    calculate_bounds(locations),
                    100
                )
            )
        }
    }

    private fun calculate_bounds(locations: List<LocationData>): LatLngBounds {
        val bounds_builder = LatLngBounds.Builder()
        locations.forEach {
            bounds_builder.include(LatLng(it.latitude, it.longitude))
        }
        return bounds_builder.build()
    }

    private fun start_playback() {
        if (location_history.isEmpty()) {
            Toast.makeText(this, "No locations to playback", Toast.LENGTH_SHORT).show()
            return
        }

        binding.btnPlayback.visibility = View.GONE
        binding.btnStop.visibility = View.VISIBLE

        var index = 0
        val duration = 3000L

        playback_runnable = object : Runnable {
            override fun run() {
                if (index < location_history.size) {
                    val location = location_history[index]

                    markers.forEach { marker ->
                        if (marker.tag != location.id) {
                            marker.isVisible = false
                        }
                    }

                    markers.find { it.tag == location.id }?.let { marker ->
                        marker.isVisible = true
                        marker.setIcon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                        m_map.animateCamera(
                            CameraUpdateFactory.newLatLngZoom(
                                LatLng(location.latitude, location.longitude), 15f
                            )
                        )
                    }

                    index++
                    handler.postDelayed(this, duration)
                } else {
                    stop_playback()
                }
            }
        }

        handler.post(playback_runnable!!)
    }

    private fun stop_playback() {
        playback_runnable?.let {
            handler.removeCallbacks(it)
        }
        binding.btnPlayback.visibility = View.VISIBLE
        binding.btnStop.visibility = View.GONE

        markers.forEach { marker ->
            marker.isVisible = true
            marker.setIcon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE))
        }

        if (location_history.isNotEmpty()) {
            m_map.animateCamera(
                CameraUpdateFactory.newLatLngBounds(
                    calculate_bounds(location_history),
                    100
                )
            )
        }
    }

    private fun format_time(timestamp: Long): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        realm.close()
    }
}