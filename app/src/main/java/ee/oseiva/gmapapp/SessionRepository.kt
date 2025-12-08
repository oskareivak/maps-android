package ee.oseiva.gmapapp

import android.location.Location
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

object SessionRepository {

    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation = _currentLocation.asStateFlow()

    private val _pathPoints = MutableStateFlow<List<Location>>(emptyList())
    val pathPoints = _pathPoints.asStateFlow()

    private val _checkpoints = MutableStateFlow<List<Location>>(emptyList())
    val checkpoints = _checkpoints.asStateFlow()

    private val _waypoint = MutableStateFlow<Location?>(null)
    val waypoint = _waypoint.asStateFlow()

    val totalDistance = MutableStateFlow(0f)
    val totalSessionDuration = MutableStateFlow("00:00:00")

    val distanceFromCP = MutableStateFlow(0f)
    val distanceFromCPDirect = MutableStateFlow(0f)
    val distanceFromWP = MutableStateFlow(0f)
    val distanceFromWPDirect = MutableStateFlow(0f)

    private val _isSessionOngoing = MutableStateFlow(false)
    val isSessionOngoing = _isSessionOngoing.asStateFlow()

    private var sessionStartTime = 0L
    private var timerJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main)


    fun startSession() {
        if (_isSessionOngoing.value) return

        _isSessionOngoing.value = true
        resetData()
        sessionStartTime = System.currentTimeMillis()

        timerJob?.cancel()
        timerJob = scope.launch {
            while (_isSessionOngoing.value) {
                val elapsed = System.currentTimeMillis() - sessionStartTime
                totalSessionDuration.value = formatDuration(elapsed)
                delay(1000)
            }
        }
    }

    fun stopSession() {
        _isSessionOngoing.value = false
        timerJob?.cancel()
    }

    fun resetData() {
        _pathPoints.value = emptyList()
        _checkpoints.value = emptyList()
        _waypoint.value = null
        _currentLocation.value = null
        totalDistance.value = 0f
        distanceFromCP.value = 0f
        distanceFromWP.value = 0f
        totalSessionDuration.value = "00:00:00"
    }

    // Called by LocationService when GPS updates
    fun processLocationUpdate(location: Location) {
        if (!_isSessionOngoing.value) return

        val prevLoc = _pathPoints.value.lastOrNull()
        _currentLocation.value = location
        _pathPoints.value = _pathPoints.value + location

        if (prevLoc != null) {
            val dist = prevLoc.distanceTo(location)
            totalDistance.value += dist

            if (_checkpoints.value.isNotEmpty()) {
                distanceFromCP.value += dist
            }
            if (_waypoint.value != null) {
                distanceFromWP.value += dist
            }
            checkpoints.value.lastOrNull()?.let { lastCP ->
                distanceFromCPDirect.value = lastCP.distanceTo(location)
            }
            waypoint.value?.let { wp ->
                distanceFromWPDirect.value = wp.distanceTo(location)
            }
        }
    }

    fun addCheckpoint() {
        if (isSessionOngoing.value) {
            _currentLocation.value?.let { loc ->
                _checkpoints.value = _checkpoints.value + loc
                distanceFromCP.value = 0f
                distanceFromCPDirect.value = 0f
            }
        }
    }

    fun addWaypoint() {
        if (isSessionOngoing.value) {
            _currentLocation.value?.let { loc ->
                _waypoint.value = loc
                distanceFromWP.value = 0f
                distanceFromWPDirect.value = 0f
            }
        }
    }

    private fun formatDuration(millis: Long): String {
        val h = TimeUnit.MILLISECONDS.toHours(millis)
        val m = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
        val s = TimeUnit.MILLISECONDS.toSeconds(millis) % 60
        return String.format("%02d:%02d:%02d", h, m, s)
    }
}