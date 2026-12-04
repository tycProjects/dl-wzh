package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.domain.model.CityLocation
import java.util.TimeZone
import kotlin.math.roundToInt

object DeviceLocationHelper {
    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun getLastKnownCityLocation(context: Context): CityLocation? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            runCatching {
                if (lm.isProviderEnabled(provider)) {
                    val loc = lm.getLastKnownLocation(provider)
                    if (loc != null && (best == null || loc.accuracy < best!!.accuracy)) {
                        best = loc
                    }
                }
            }
        }
        val loc = best ?: return null
        return CityLocation(
            name = "GPS (${String.format("%.2f", loc.latitude)}, ${String.format("%.2f", loc.longitude)})",
            country = "Current GPS",
            latitude = loc.latitude,
            longitude = loc.longitude,
            timeZoneId = TimeZone.getDefault().id,
            isGps = true
        )
    }
}

data class CompassReading(
    val azimuthDegrees: Float = 0f,
    val hasSensors: Boolean = true,
    val accuracyLabel: String = "Calibrated"
)

@Composable
fun rememberCompassReading(): State<CompassReading> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(CompassReading()) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (accelerometer == null || magnetometer == null) {
            state.value = CompassReading(azimuthDegrees = 0f, hasSensors = false, accuracyLabel = "Compass sensors unavailable")
            onDispose {}
        } else {
            val gravity = FloatArray(3)
            val geomagnetic = FloatArray(3)
            var hasGravity = false
            var hasGeo = false
            var accuracyStatus = SensorManager.SENSOR_STATUS_ACCURACY_HIGH

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val alpha = 0.82f
                    if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                        gravity[0] = alpha * gravity[0] + (1 - alpha) * event.values[0]
                        gravity[1] = alpha * gravity[1] + (1 - alpha) * event.values[1]
                        gravity[2] = alpha * gravity[2] + (1 - alpha) * event.values[2]
                        hasGravity = true
                    } else if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                        geomagnetic[0] = alpha * geomagnetic[0] + (1 - alpha) * event.values[0]
                        geomagnetic[1] = alpha * geomagnetic[1] + (1 - alpha) * event.values[1]
                        geomagnetic[2] = alpha * geomagnetic[2] + (1 - alpha) * event.values[2]
                        hasGeo = true
                    }
                    if (hasGravity && hasGeo) {
                        val r = FloatArray(9)
                        val i = FloatArray(9)
                        if (SensorManager.getRotationMatrix(r, i, gravity, geomagnetic)) {
                            val orientation = FloatArray(3)
                            SensorManager.getOrientation(r, orientation)
                            val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                            val accLabel = when (accuracyStatus) {
                                SensorManager.SENSOR_STATUS_UNRELIABLE,
                                SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "Calibration needed (move in figure-8)"
                                SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Medium accuracy"
                                else -> "High accuracy"
                            }
                            if (kotlin.math.abs(deg - state.value.azimuthDegrees) >= 0.5f || state.value.accuracyLabel != accLabel) {
                                state.value = CompassReading(
                                    azimuthDegrees = deg.roundToInt().toFloat(),
                                    hasSensors = true,
                                    accuracyLabel = accLabel
                                )
                            }
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                    if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD) {
                        accuracyStatus = accuracy
                    }
                }
            }

            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magnetometer, SensorManager.SENSOR_DELAY_UI)

            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    return state
}
