package com.example.userlocation

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class LocationService : Service() {

    private lateinit var fused_location_client: FusedLocationProviderClient
    private lateinit var realm: Realm
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private var location_request: LocationRequest? = null
    private var location_callback: LocationCallback? = null
    private var current_user_id: String = ""
    private val NOTIFICATION_ID = 1001

    companion object {
        const val EXTRA_USER_ID = "user_id"
        private const val CHANNEL_ID = "LocationServiceChannel"
    }

    override fun onCreate() {
        super.onCreate()
        fused_location_client = LocationServices.getFusedLocationProviderClient(this)
        create_notification_channel()
        setup_location_request()
        init_realm()
    }

    private fun init_realm() {
        val config = RealmConfiguration.create(schema = setOf(LocationData::class, User::class))
        realm = Realm.open(config)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, start_id: Int): Int {
        intent?.let {
            current_user_id = it.getStringExtra(EXTRA_USER_ID) ?: ""
            start_foreground_service()
            start_location_updates()
        }
        return START_STICKY
    }

    private fun start_foreground_service() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Location Tracking")
            .setContentText("Tracking location for user: $current_user_id")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build()

        startForeground(NOTIFICATION_ID, notification)
    }

    private fun create_notification_channel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Location Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun setup_location_request() {
        location_request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            15 * 60 * 1000L
        )
            .setWaitForAccurateLocation(true)
            .setMinUpdateIntervalMillis(15 * 60 * 1000L)
            .build()
    }

    private fun start_location_updates() {
        location_callback = object : LocationCallback() {
            override fun onLocationResult(location_result: LocationResult) {
                location_result.lastLocation?.let { location ->
                    save_location(location.latitude, location.longitude)
                }
            }
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            location_request?.let { request ->
                fused_location_client.requestLocationUpdates(
                    request,
                    location_callback!!,
                    Looper.getMainLooper()
                )
            }
        }
    }

    private fun save_location(lat: Double, lng: Double) {
        scope.launch {
            try {
                realm.write {
                    val location = LocationData(lat, lng, current_user_id)
                    copyToRealm(location)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        location_callback?.let {
            fused_location_client.removeLocationUpdates(it)
        }
        realm.close()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}