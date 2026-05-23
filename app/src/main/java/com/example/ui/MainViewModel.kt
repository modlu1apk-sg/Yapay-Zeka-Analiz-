package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.SensorRecord
import com.example.sensor.DeviceSensorManager
import com.example.sensor.SensorState
import com.example.ai.GeminiRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val sensorDao = db.sensorDao()
    private val sensorManager = DeviceSensorManager(application)
    private val geminiRepository = GeminiRepository()

    val sensorState: StateFlow<SensorState> = sensorManager.sensorState

    val pastRecords: StateFlow<List<SensorRecord>> = sensorDao.getAllRecords()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _currentAiResult = MutableStateFlow<String?>(null)
    val currentAiResult: StateFlow<String?> = _currentAiResult.asStateFlow()

    init {
        sensorManager.startListening()
    }

    fun setSimulatedValues(lightValue: Float, motionPulse: Float) {
        sensorManager.updateSimulatedValues(lightValue, motionPulse)
    }

    override fun onCleared() {
        super.onCleared()
        sensorManager.stopListening()
    }

    fun captureAndAnalyze(sessionName: String, notes: String = "") {
        viewModelScope.launch {
            _isAnalyzing.value = true
            
            val currentSensor = sensorState.value
            val light = currentSensor.lightLevel
            val x = currentSensor.accelX
            val y = currentSensor.accelY
            val z = currentSensor.accelZ
            val mag = currentSensor.magnitude

            val resolvedName = if (sessionName.trim().isEmpty()) {
                val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                "Ölçüm ($time)"
            } else {
                sessionName
            }

            val record = SensorRecord(
                sessionName = resolvedName,
                lightLevel = light,
                accelX = x,
                accelY = y,
                accelZ = z,
                notes = notes,
                aiAnalysis = "Yapay zeka analiz ediyor..."
            )
            
            val recordId = sensorDao.insertRecord(record)

            val analysis = geminiRepository.analyzeSensorData(light, x, y, z, mag)
            _currentAiResult.value = analysis

            sensorDao.updateAiAnalysis(recordId.toInt(), analysis)
            _isAnalyzing.value = false
        }
    }

    fun quickAnalyzeCurrent() {
        viewModelScope.launch {
            _isAnalyzing.value = true
            val currentSensor = sensorState.value
            
            val analysis = geminiRepository.analyzeSensorData(
                currentSensor.lightLevel,
                currentSensor.accelX,
                currentSensor.accelY,
                currentSensor.accelZ,
                currentSensor.magnitude
            )
            _currentAiResult.value = analysis
            _isAnalyzing.value = false
        }
    }

    fun clearPastRecords() {
        viewModelScope.launch {
            sensorDao.deleteAll()
        }
    }

    fun deleteRecord(recordId: Int) {
        viewModelScope.launch {
            sensorDao.deleteRecordById(recordId)
        }
    }

    fun dismissAiResult() {
        _currentAiResult.value = null
    }
}
