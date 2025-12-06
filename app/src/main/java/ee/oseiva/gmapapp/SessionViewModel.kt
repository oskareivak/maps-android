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

class SessionViewModel(
    private val sharedLocationManager: SharedLocationManager
) : ViewModel() {

    val currentLocation = MutableStateFlow<Location?>(null)

    val pathPoints = MutableStateFlow<List<Location>>(emptyList())

    // Checkpoints (permanent)
    val checkpoints = MutableStateFlow<List<Location>>(emptyList())

    // Waypoint (single temporary)
    val waypoint = MutableStateFlow<Location?>(null)

    val totalDistance = MutableStateFlow(0f)
    val totalSessionDuration = MutableStateFlow("00:00:00")
    val distanceFromCP = MutableStateFlow(0f)
    val distanceFromCPDirect = MutableStateFlow(0f)
    val distanceFromWP = MutableStateFlow(0f)
    val distanceFromWPDirect = MutableStateFlow(0f)

    // Internal tracking for time
    private var sessionStartTime: Long = 0L
    private var timerJob: Job? = null

    val sessionOngoing = MutableStateFlow(false)

    init {
        // Collect location updates
        viewModelScope.launch {
            sharedLocationManager.locationFlow().collect { loc ->
                if (sessionOngoing.value) {
                    updateLocation(loc)
                }
            }
        }
    }

    fun startSession() {
        sessionOngoing.value = true

        pathPoints.value = emptyList()
        checkpoints.value = emptyList()
        waypoint.value = null

        totalDistance.value = 0f
        distanceFromCP.value = 0f
        distanceFromCPDirect.value = 0f
        distanceFromWP.value = 0f
        distanceFromWPDirect.value = 0f

        totalSessionDuration.value = "00:00:00"
        sessionStartTime = System.currentTimeMillis()
        startTimer()
    }

    private fun startTimer() {
        timerJob?.cancel() // Cancel any existing job
        timerJob = viewModelScope.launch {
            while (sessionOngoing.value) {
                val elapsedMillis = System.currentTimeMillis() - sessionStartTime
                totalSessionDuration.value = formatDuration(elapsedMillis)
                delay(1000) // Update every second
            }
        }
    }

    fun stopSession() {
        sessionOngoing.value = false
    }

    fun addCheckpoint(location: Location) {
        if (sessionOngoing.value && currentLocation.value != null) {
            checkpoints.value = checkpoints.value + location
            distanceFromCP.value = 0f
            distanceFromCPDirect.value = 0f
        }
    }

    fun addWaypoint(location: Location) {
        if (sessionOngoing.value && currentLocation.value != null) {
            waypoint.value = location
            distanceFromWP.value = 0f
            distanceFromWPDirect.value = 0f
        }
    }

    private fun updateLocation(location: Location) {
        currentLocation.value = location

        // Get the previous location to calculate the segment
        val lastLoc = pathPoints.value.lastOrNull()

        // Update path
        pathPoints.value = pathPoints.value + location

        if (lastLoc != null) {
            val segmentDistance = lastLoc.distanceTo(location)

            totalDistance.value += segmentDistance

            if (checkpoints.value.isNotEmpty()) {
                distanceFromCP.value += segmentDistance
            }

            if (waypoint.value != null) {
                distanceFromWP.value += segmentDistance
            }

            checkpoints.value.lastOrNull()?.let { lastCP ->
                distanceFromCPDirect.value = lastCP.distanceTo(location)
            }

            waypoint.value?.let { wp ->
                distanceFromWPDirect.value = wp.distanceTo(location)
            }
        }
    }

    private fun formatDuration(millis: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(millis)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
        val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60
        return String.format("%02d:%02d:%02d", hours, minutes, seconds)
    }
}
