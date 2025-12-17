package ee.oseiva.gmapapp

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.util.Log
import ee.oseiva.gmapapp.dal.AppDatabase
import ee.oseiva.gmapapp.domain.GpsLocation
import ee.oseiva.gmapapp.domain.GpsSession
import ee.oseiva.gmapapp.utility.Network
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.concurrent.TimeUnit
import ee.oseiva.gmapapp.utility.SyncManager
import ee.oseiva.gmapapp.utility.SyncManager.runSessionAndLocationSync


object SessionRepository {

    private var db: AppDatabase? = null

    fun setDatabase(database: AppDatabase) {
        this.db = database
    }

    private var currentSessionId: Int = 0

    private var currentSessionBackendId: String = ""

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

    val paceSinceSessionStart = MutableStateFlow("0:00")
    val paceSinceCP = MutableStateFlow("0:00")
    val paceSinceWP = MutableStateFlow("0:00")

    val distanceFromCP = MutableStateFlow(0f)
    val distanceFromCPDirect = MutableStateFlow(0f)
    val distanceFromWP = MutableStateFlow(0f)
    val distanceFromWPDirect = MutableStateFlow(0f)

    private val _isSessionOngoing = MutableStateFlow(false)
    val isSessionOngoing = _isSessionOngoing.asStateFlow()

    private var sessionStartTime = 0L
    private var CPStartTime = 0L
    private var WPStartTime = 0L
    private var timerJob: Job? = null
    private var syncJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main)


    fun startSession(
        context: Context,
        formName: String,
        formDescription: String,
        gpsSessionTypeId: String
    ) {
        if (_isSessionOngoing.value) return
        val appContext = context.applicationContext
        _isSessionOngoing.value = true
        resetData()
        sessionStartTime = System.currentTimeMillis()

        // 💡 Launch one structured coroutine for the whole setup
        CoroutineScope(Dispatchers.IO).launch {
            val newSession = GpsSession(
                name = formName,
                description = formDescription,
                gpsSessionTypeId = gpsSessionTypeId,
                recordedAt = Instant.now().toString()
            )

            // 1. Get Local ID
            val localId = (db?.gpsSessionDao?.insert(newSession) ?: 0L).toInt()
            currentSessionId = localId

            // 2. Immediate Initial Sync to get Backend GUID
            if (localId != 0 && Network.isInternetAvailable(appContext)) {
                if (SyncManager.syncStartedSession(appContext, localId)) {
                    // Ensure the variable is set BEFORE the location updates start flowing
                    currentSessionBackendId =
                        db?.gpsSessionDao?.getSessionBackendIdByLocalId(localId) ?: ""
                }

                // 3. Start the Timers/Sync Jobs ONLY after DB setup is ready
                launch(Dispatchers.Main) {
                    startTimerAndSyncJobs(appContext)
                }
            }
        }
    }

    private fun startTimerAndSyncJobs(context: Context) {
        val sharedPreferences = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

        timerJob?.cancel()
        timerJob = scope.launch {
            while (_isSessionOngoing.value) {
                totalSessionDuration.value =
                    formatDuration(System.currentTimeMillis() - sessionStartTime)
                delay(1000)
            }
        }

        syncJob?.cancel()
        val syncSetting = sharedPreferences.getInt("_syncSetting", 1)
        Log.e("sessionrepo sync", "Sync-setting is: $syncSetting inside sessionrepo.")

        if (syncSetting != 1) { // 1 is real-time, no job needed
            syncJob = scope.launch(Dispatchers.IO) {
                while (_isSessionOngoing.value) {
                    try {
                        SyncManager.runSessionAndLocationSync(context)
                    } catch (e: Exception) {
                        Log.e("SessionRepository", "runSessionAndLocationSync exception:\n $e.")
                    }
                    val delayTime = if (syncSetting == 2) 10000L else 30000L
                    delay(delayTime)
                }
            }
        }
    }

    fun stopSession(context: Context) {
        _isSessionOngoing.value = false
        timerJob?.cancel()
        syncJob?.cancel()

        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            if (currentSessionId != 0) {
                // TODO: add necessary database operations
                if (Network.isInternetAvailable(context)) {
                    if (SyncManager.syncFinalSession(appContext, currentSessionId)) {
                        currentSessionBackendId =
                            (db?.gpsSessionDao?.getSessionBackendIdByLocalId(currentSessionId)
                                ?: "")
                    }
                    SyncManager.runGlobalCleanupAndSync(context) // also run cleanup and all sync jobs
                }
                currentSessionId = 0
            }
        }
    }

    fun resetData() {
        _pathPoints.value = emptyList()
        _checkpoints.value = emptyList()
        _waypoint.value = null
        _currentLocation.value = null
        totalDistance.value = 0f
        distanceFromCP.value = 0f
        distanceFromCPDirect.value = 0f
        distanceFromWP.value = 0f
        distanceFromWPDirect.value = 0f
        totalSessionDuration.value = "00:00:00"
        paceSinceSessionStart.value = "0:00"
        paceSinceCP.value = "0:00"
        paceSinceWP.value = "0:00"
        CPStartTime = 0L
        WPStartTime = 0L
    }

    // Called by LocationService when GPS updates
    fun processLocationUpdate(context: Context, location: Location) {
        // TODO: implement check to throw away locations that are obviously too far from user.
        if (!_isSessionOngoing.value) return

        if (location.accuracy > 50) return

        val prevLoc = _pathPoints.value.lastOrNull()
        _currentLocation.value = location
        _pathPoints.value = _pathPoints.value + location

        if (prevLoc != null) {
            val dist = prevLoc.distanceTo(location)

            val timeDeltaSeconds = (location.time - prevLoc.time) / 1000.0

            // 2. Realistic Movement Filter
            // Calculate speed: distance / time.
            // 20 m/s is ~72 km/h. If they are walking/running, even 10 m/s (36 km/h) is very fast.
            val speedMps = if (timeDeltaSeconds > 0) dist / timeDeltaSeconds else 0.0

            // Filter out impossible jumps (e.g., 300 meters in 1 second)
            if (speedMps > 20.0) { // && dist > 100
                Log.e("GPS_FILTER", "Discarded jump: $dist m in $timeDeltaSeconds s")
                return
            }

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

//            If we don't want pace to grow when no movement, then:
//            if (prevLoc != location) {
//
//            }

            // Update pace
            val currentSessionDuration = System.currentTimeMillis() - sessionStartTime
            paceSinceSessionStart.value = getPace(currentSessionDuration, totalDistance.value)

            val currentCPSessionDuration = System.currentTimeMillis() - CPStartTime
            paceSinceCP.value = getPace(currentCPSessionDuration, distanceFromCP.value)

            val currentWPSessionDuration = System.currentTimeMillis() - WPStartTime
            paceSinceWP.value = getPace(currentWPSessionDuration, distanceFromWP.value)
        }

        val sharedPreferences = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

        val syncSetting = sharedPreferences.getInt("_syncSetting", 1)

        CoroutineScope(Dispatchers.IO).launch {
            if (currentSessionId != 0) {
                val point = GpsLocation(
                    sessionId = currentSessionId,
                    recordedAt = Instant.now().toString(),
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracy = location.accuracy.toDouble(),
                    altitude = location.altitude,
                    verticalAccuracy = location.verticalAccuracyMeters.toDouble(),
                    gpsLocationTypeId = "00000000-0000-0000-0000-000000000001"
                )
                val locationLocalId = (db?.gpsLocationDao?.insert(point) ?: 0L).toInt()

                if (Network.isInternetAvailable(context) && currentSessionBackendId != "" && syncSetting == 1) {
                    SyncManager.syncLocationLive(context, locationLocalId, currentSessionBackendId)
                }
            }
        }

    }

    fun addCheckpoint(context: Context) {
        if (isSessionOngoing.value) {
            _currentLocation.value?.let { loc ->
                _checkpoints.value = _checkpoints.value + loc
                distanceFromCP.value = 0f
                distanceFromCPDirect.value = 0f
                CPStartTime = System.currentTimeMillis()
                paceSinceCP.value = "0:00"

                val sharedPreferences =
                    context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

                val syncSetting = sharedPreferences.getInt("_syncSetting", 1)

                // Add to local DB
                CoroutineScope(Dispatchers.IO).launch {
                    if (currentSessionId != 0) {
                        val point = GpsLocation(
                            sessionId = currentSessionId,
                            recordedAt = Instant.now().toString(),
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            accuracy = loc.accuracy.toDouble(),
                            altitude = loc.altitude,
                            verticalAccuracy = 0.0,
                            gpsLocationTypeId = "00000000-0000-0000-0000-000000000003"
                        )
                        val locationLocalId = (db?.gpsLocationDao?.insert(point) ?: 0L).toInt()

                        if (Network.isInternetAvailable(context) && currentSessionBackendId != "" && syncSetting == 1) {
                            SyncManager.syncLocationLive(
                                context,
                                locationLocalId,
                                currentSessionBackendId
                            )
                        }
                    }
                }

            }
        }
    }

    fun addWaypoint() {
        if (isSessionOngoing.value) {
            _currentLocation.value?.let { loc ->
                _waypoint.value = loc
                distanceFromWP.value = 0f
                distanceFromWPDirect.value = 0f
                WPStartTime = System.currentTimeMillis()
                paceSinceWP.value = "0:00"
                // WPs do not get saved to DB. -
                // https://courses.taltech.akaver.com/native/assignments/final
            }
        }
    }

    @SuppressLint("DefaultLocale")
    private fun formatDuration(millis: Long): String {
        val h = TimeUnit.MILLISECONDS.toHours(millis)
        val m = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
        val s = TimeUnit.MILLISECONDS.toSeconds(millis) % 60
        return String.format("%02d:%02d:%02d", h, m, s)
    }

    private fun getPace(durationMillis: Long, distanceMeters: Float): String {
        if (distanceMeters <= 0f) return "0:00"

        // 1. Calculate Seconds per Kilometer
        // Formula: (Duration in Seconds) / (Distance in KM)
        val distanceKm = distanceMeters / 1000f
        val durationSeconds = durationMillis / 1000f

        val secondsPerKm = durationSeconds / distanceKm

        // 2. Convert to Minutes and Seconds
        val paceMin = (secondsPerKm / 60).toInt()
        val paceSec = (secondsPerKm % 60).toInt()

        // 3. Format as MM:SS /km
        return "%d:%02d".format(paceMin, paceSec)
    }
}