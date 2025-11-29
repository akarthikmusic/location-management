package com.example.userlocation

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.userlocation.databinding.ActivityLoginBinding
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import io.realm.kotlin.ext.query
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var realm: Realm
    private lateinit var prefs: SharedPreferences
    private var fused_location_client: FusedLocationProviderClient? = null

    companion object {
        private const val LOCATION_PERMISSION_REQUEST = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = getSharedPreferences("user_prefs", MODE_PRIVATE)

        val config = RealmConfiguration.create(
            schema = setOf(User::class, LocationData::class)
        )
        realm = Realm.open(config)

        check_auto_login()

        binding.login.setOnClickListener {
            if (check_location_permission()) {
                handle_login()
            } else {
                request_location_permission()
            }
        }
        binding.signup.setOnClickListener {
            lifecycleScope.launch { handle_signup() }
        }
        binding.switchuser.setOnClickListener { show_user_list() }
    }

    private fun check_location_permission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun request_location_permission() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
            LOCATION_PERMISSION_REQUEST
        )
    }

    override fun onRequestPermissionsResult(
        request_code: Int,
        permissions: Array<out String>,
        grant_results: IntArray
    ) {
        super.onRequestPermissionsResult(request_code, permissions, grant_results)
        if (request_code == LOCATION_PERMISSION_REQUEST) {
            if (grant_results.isNotEmpty() && grant_results[0] == PackageManager.PERMISSION_GRANTED) {
                handle_login()
            } else {
                Toast.makeText(this, "Location permission required", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun check_auto_login() {
        val saved_user_id = prefs.getString("current_user_id", null)
        if (saved_user_id != null) {
            val user = realm.query<User>("id == $0", saved_user_id).first().find()
            if (user != null) {
                start_main_activity(saved_user_id)
                finish()
                return
            } else {
                prefs.edit().clear().apply()
            }
        }
    }

    private fun handle_login() {
        val email = binding.email.text.toString().trim()
        val password = binding.password.text.toString().trim()

        if (email.isNotEmpty() && password.isNotEmpty()) {
            val user = realm.query<User>("email == $0", email).first().find()
            if (user != null && user.password == password) {
                prefs.edit().putString("current_user_id", user.id).apply()
                save_current_location(user.id)
            } else {
                Toast.makeText(this, "Invalid email or password", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "Please enter email and password", Toast.LENGTH_SHORT).show()
        }
    }

    private fun save_current_location(user_id: String) {
        if (!check_location_permission()) {
            Toast.makeText(this, "location permission denied", Toast.LENGTH_SHORT).show()
            start_main_activity(user_id)
            return
        }

        val fused_location_client = LocationServices.getFusedLocationProviderClient(this)

        fused_location_client.lastLocation
            .addOnSuccessListener { location: Location? ->
                location?.let {
                    lifecycleScope.launch {
                        realm.write {
                            val location_data = LocationData(it.latitude, it.longitude, user_id)
                            copyToRealm(location_data)
                        }
                        Toast.makeText(this@LoginActivity, "Login location saved!", Toast.LENGTH_SHORT).show()
                    }
                }
                start_main_activity(user_id)
            }
            .addOnFailureListener {
                Toast.makeText(this, "Location not available", Toast.LENGTH_SHORT).show()
                start_main_activity(user_id)
            }
    }

    private suspend fun handle_signup() {
        val email = binding.email.text.toString().trim()
        val password = binding.password.text.toString().trim()
        val name = binding.name.text.toString().trim()

        if (email.isNotEmpty() && password.isNotEmpty() && name.isNotEmpty()) {
            try {
                realm.write {
                    if (query<User>("email == $0", email).find().isNotEmpty()) {
                        runOnUiThread {
                            Toast.makeText(this@LoginActivity, "User already exists", Toast.LENGTH_SHORT).show()
                        }
                        return@write
                    }
                    val user = User(email, name, password)
                    copyToRealm(user)
                }

                val new_user = realm.query<User>("email == $0", email).first().find()
                new_user?.let {
                    prefs.edit().putString("current_user_id", it.id).apply()
                    if (check_location_permission()) {
                        save_current_location(it.id)
                    } else {
                        start_main_activity(it.id)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this@LoginActivity, "Signup failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
        }
    }

    private fun show_user_list() {
        val users = realm.query<User>().find()
        if (users.isEmpty()) {
            Toast.makeText(this, "No users found", Toast.LENGTH_SHORT).show()
        } else {
            val user_names = users.map { "${it.name} (${it.email})" }
            Toast.makeText(this, "Users: ${user_names.joinToString()}", Toast.LENGTH_LONG).show()
        }
    }

    private fun start_main_activity(user_id: String) {
        val intent = Intent(this, MainActivity::class.java)
        intent.putExtra("USER_ID", user_id)
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        realm.close()
    }
}