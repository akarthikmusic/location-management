package com.example.userlocation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.userlocation.databinding.ActivityMainBinding
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import io.realm.kotlin.ext.query
import io.realm.kotlin.query.Sort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var realm: Realm
    private lateinit var location_adapter: LocationAdapter
    private var current_user_id: String = ""
    private val location_permission_launcher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { is_granted ->
        if (is_granted) start_location_service()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val config = RealmConfiguration.create(
            schema = setOf(User::class, LocationData::class)
        )
        realm = Realm.open(config)
        current_user_id = intent.getStringExtra("USER_ID") ?: ""

        setup_recycler_view()
        load_locations()
        check_location_permission()

        binding.btnMap.setOnClickListener {
            startActivity(Intent(this, MapActivity::class.java).apply {
                putExtra("USER_ID", current_user_id)
            })
        }

        binding.btnLogout.setOnClickListener {
            getSharedPreferences("user_prefs", MODE_PRIVATE)
                .edit()
                .clear()
                .apply()

            stop_location_service()

            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }
    }

    private fun stop_location_service() {
        val service_intent = Intent(this, LocationService::class.java)
        stopService(service_intent)
    }

    private fun setup_recycler_view() {
        location_adapter = LocationAdapter { location: LocationData ->
            val intent = Intent(this, MapActivity::class.java).apply {
                putExtra("USER_ID", current_user_id)
                putExtra("LATITUDE", location.latitude)
                putExtra("LONGITUDE", location.longitude)
                putExtra("TIMESTAMP", location.timestamp)
            }
            startActivity(intent)

        }
        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = location_adapter
        }
    }

    private fun load_locations() {
        CoroutineScope(Dispatchers.IO).launch {
            val locations = realm.query<LocationData>("userId == $0", current_user_id)
                .sort("timestamp", Sort.DESCENDING)
                .find()

            withContext(Dispatchers.Main) {
                location_adapter.submitList(locations)

                if (locations.isEmpty()) {
                    binding.recyclerView.visibility = View.GONE
                } else {
                    binding.recyclerView.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun check_location_permission() {
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED -> {
                start_location_service()
            }
            else -> {
                location_permission_launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }

    private fun start_location_service() {
        val service_intent = Intent(this, LocationService::class.java)
        service_intent.putExtra(LocationService.EXTRA_USER_ID, current_user_id)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(service_intent)
        } else {
            startService(service_intent)
        }
    }

    override fun onResume() {
        super.onResume()
        load_locations()
    }

    override fun onDestroy() {
        super.onDestroy()
        realm.close()
    }
}