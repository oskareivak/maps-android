package ee.oseiva.gmapapp

import android.location.Location
import androidx.core.util.TimeUtils.formatDuration
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

    // UI Events call Repository methods
    fun startSession() = SessionRepository.startSession()
    fun stopSession() = SessionRepository.stopSession()
    fun addCheckpoint() = SessionRepository.addCheckpoint()
    fun addWaypoint() = SessionRepository.addWaypoint()
}
