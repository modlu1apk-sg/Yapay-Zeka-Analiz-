package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sqrt

data class SensorState(
    val lightLevel: Float = 0f,
    val accelX: Float = 0f,
    val accelY: Float = 0f,
    val accelZ: Float = 0f,
    val hasLightSensor: Boolean = false,
    val hasAccelSensor: Boolean = false,
    val magnitude: Float = 9.81f,
    val isSimulationActive: Boolean = false
)

class DeviceSensorManager(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
    private val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _sensorState = MutableStateFlow(
        SensorState(
            hasLightSensor = lightSensor != null,
            hasAccelSensor = accelSensor != null
        )
    )
    val sensorState: StateFlow<SensorState> = _sensorState.asStateFlow()

    private var simulatedLightValue = 120f
    private var simulatedAccelPulse = 0f

    private var lastLightValue = 0f
    private var lastAccelX = 0f
    private var lastAccelY = 0f
    private var lastAccelZ = 0f
    private var lastMagnitude = 9.81f
    private var lastEmitTime = 0L

    fun startListening() {
        if (lightSensor != null) {
            sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            _sensorState.value = _sensorState.value.copy(isSimulationActive = true)
        }

        if (accelSensor != null) {
            sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            _sensorState.value = _sensorState.value.copy(isSimulationActive = true)
        }

        // Set initial values for non-hardware fallbacks
        updateMockState()
    }

    fun stopListening() {
        sensorManager.unregisterListener(this)
    }

    fun updateSimulatedValues(lightValue: Float, movementPulse: Float) {
        simulatedLightValue = lightValue
        simulatedAccelPulse = movementPulse
        updateMockState()
    }

    private fun updateMockState() {
        val currentState = _sensorState.value
        // Use real or simulated depending on presence
        val light = if (currentState.hasLightSensor) currentState.lightLevel else simulatedLightValue
        
        val x = if (currentState.hasAccelSensor) {
            currentState.accelX
        } else {
            // Generate periodic mock values around simulated gravity
            (kotlin.math.sin(System.currentTimeMillis() / 400.0) * simulatedAccelPulse * 2.0).toFloat()
        }
        
        val y = if (currentState.hasAccelSensor) {
            currentState.accelY
        } else {
            (kotlin.math.cos(System.currentTimeMillis() / 500.0) * simulatedAccelPulse * 1.5).toFloat()
        }

        val z = if (currentState.hasAccelSensor) {
            currentState.accelZ
        } else {
            9.81f + (kotlin.math.sin(System.currentTimeMillis() / 600.0) * simulatedAccelPulse * 0.8f).toFloat()
        }

        val magn = sqrt(x * x + y * y + z * z)

        _sensorState.value = currentState.copy(
            lightLevel = light,
            accelX = x,
            accelY = y,
            accelZ = z,
            magnitude = magn,
            isSimulationActive = !currentState.hasLightSensor || !currentState.hasAccelSensor
        )
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        when (event.sensor.type) {
            Sensor.TYPE_LIGHT -> {
                lastLightValue = event.values[0]
            }
            Sensor.TYPE_ACCELEROMETER -> {
                lastAccelX = event.values[0]
                lastAccelY = event.values[1]
                lastAccelZ = event.values[2]
                lastMagnitude = sqrt(lastAccelX * lastAccelX + lastAccelY * lastAccelY + lastAccelZ * lastAccelZ)
            }
        }

        val currentTime = System.currentTimeMillis()
        if (currentTime - lastEmitTime >= 80) { // Limit updates to max 12.5Hz to prevent frame dropping & OS UI channel disposal
            lastEmitTime = currentTime
            val current = _sensorState.value
            _sensorState.value = current.copy(
                lightLevel = if (current.hasLightSensor) lastLightValue else simulatedLightValue,
                accelX = if (current.hasAccelSensor) lastAccelX else current.accelX,
                accelY = if (current.hasAccelSensor) lastAccelY else current.accelY,
                accelZ = if (current.hasAccelSensor) lastAccelZ else current.accelZ,
                magnitude = if (current.hasAccelSensor) lastMagnitude else current.magnitude
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }
}
