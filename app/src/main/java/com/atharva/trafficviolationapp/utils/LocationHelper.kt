package com.atharva.trafficviolationapp.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await

/**
 * Helper for capturing GPS location when reporting violations.
 */
object LocationHelper {

    private const val TAG = "LocationHelper"

    /**
     * Check if location permissions are granted.
     */
    fun hasLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Check if location services are enabled on the device.
     */
    fun isLocationEnabled(context: Context): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    /**
     * Get current location using FusedLocationProviderClient.
     * Returns Pair<latitude, longitude> or null if failed.
     */
    suspend fun getCurrentLocation(context: Context): Pair<Double, Double>? {
        if (!hasLocationPermission(context)) {
            Log.w(TAG, "⚠️ Location permission not granted")
            return null
        }

        if (!isLocationEnabled(context)) {
            Log.w(TAG, "⚠️ Location services disabled")
            return null
        }

        return try {
            val fusedLocationClient: FusedLocationProviderClient =
                LocationServices.getFusedLocationProviderClient(context)

            val cancellationTokenSource = CancellationTokenSource()

            val location: Location? = fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cancellationTokenSource.token
            ).await()

            if (location != null) {
                Log.d(TAG, "📍 Location: ${location.latitude}, ${location.longitude}")
                Pair(location.latitude, location.longitude)
            } else {
                Log.w(TAG, "⚠️ Location is null, trying last known location")
                getLastKnownLocation(context)
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "❌ Security exception: ${e.message}", e)
            null
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to get location: ${e.message}", e)
            null
        }
    }

    /**
     * Fallback: Get last known location if current location fails.
     */
    suspend fun getLastKnownLocation(context: Context): Pair<Double, Double>? {
        if (!hasLocationPermission(context)) {
            return null
        }

        return try {
            val fusedLocationClient: FusedLocationProviderClient =
                LocationServices.getFusedLocationProviderClient(context)

            val location: Location? = fusedLocationClient.lastLocation.await()

            if (location != null) {
                Log.d(TAG, "📍 Last known location: ${location.latitude}, ${location.longitude}")
                Pair(location.latitude, location.longitude)
            } else {
                Log.w(TAG, "⚠️ No last known location available")
                null
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "❌ Security exception: ${e.message}", e)
            null
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to get last location: ${e.message}", e)
            null
        }
    }

    /**
     * Get location as formatted string for display.
     */
    suspend fun getLocationString(context: Context): String {
        val location = getCurrentLocation(context)
        return if (location != null) {
            "Lat: ${String.format("%.6f", location.first)}, Lon: ${String.format("%.6f", location.second)}"
        } else {
            "Location unavailable"
        }
    }

    /**
     * Calculate distance between two locations in meters.
     */
    fun calculateDistance(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Float {
        val results = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, results)
        return results[0]
    }

    /**
     * Format coordinates for display.
     */
    fun formatCoordinates(latitude: Double?, longitude: Double?): String {
        return if (latitude != null && longitude != null) {
            "${String.format("%.6f", latitude)}, ${String.format("%.6f", longitude)}"
        } else {
            "Not available"
        }
    }
}