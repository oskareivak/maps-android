package ee.oseiva.gmapapp

import android.location.Location
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.util.TimeUtils.formatDuration
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ee.oseiva.gmapapp.domain.GpsSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class SessionViewModel : ViewModel() {

    // Direct link to Repository data
    val currentLocation = SessionRepository.currentLocation
    val pathPoints = SessionRepository.pathPoints
    val checkpoints = SessionRepository.checkpoints
    val waypoint = SessionRepository.waypoint
    val totalDistance = SessionRepository.totalDistance
    val totalSessionDuration = SessionRepository.totalSessionDuration
    val paceSinceSessionStart = SessionRepository.paceSinceSessionStart
    val paceSinceCP = SessionRepository.paceSinceCP
    val paceSinceWP = SessionRepository.paceSinceWP
    val distanceFromCP = SessionRepository.distanceFromCP

    val distanceFromCPDirect = SessionRepository.distanceFromCPDirect
    val distanceFromWP = SessionRepository.distanceFromWP
    val distanceFromWPDirect = SessionRepository.distanceFromWPDirect
    val sessionOngoing = SessionRepository.isSessionOngoing

    var showConfirmStopDialog by mutableStateOf(false)
    var keepMapOnUserLocation by mutableStateOf(true)

    var isCompassVisible by mutableStateOf(true)


    // UI Events call Repository methods
    fun startSession() = SessionRepository.startSession()
    fun stopSession() = SessionRepository.stopSession()
    fun addCheckpoint() = SessionRepository.addCheckpoint()
    fun addWaypoint() = SessionRepository.addWaypoint()
    fun resetData() = SessionRepository.resetData()

    fun startConfirmDialog() {
        showConfirmStopDialog = true
    }
    fun dismissConfirmDialog() {
        showConfirmStopDialog = false
    }

    fun startKeepingMapCentered() {
        keepMapOnUserLocation = true
    }
    fun stopKeepingMapCentered() {
        keepMapOnUserLocation = false
    }

    fun toggleCompassVisibility() {
        isCompassVisible = !isCompassVisible
    }
}
