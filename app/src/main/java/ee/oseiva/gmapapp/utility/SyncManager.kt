
package ee.oseiva.gmapapp.utility

import android.content.Context
import android.util.Log
import ee.oseiva.gmapapp.api.GpsLocationService
import ee.oseiva.gmapapp.api.GpsSessionService
import ee.oseiva.gmapapp.api.NetworkResult
import ee.oseiva.gmapapp.dal.AppDatabase
import io.ktor.http.content.MultiPartData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SyncManager {
    private const val TAG = "SyncManager"

    /**
     * Takes a local session ID, reads it from DB, sends to backend,
     * and updates the DB with the result ID.
     * * @param context We need context to access DB and API, but we won't store it.
     */
    suspend fun syncStartedSession(context: Context, localId: Int): Boolean = withContext(Dispatchers.IO) {
        val database = AppDatabase.getInstance(context)
        val api = GpsSessionService(context)

        val session = database.gpsSessionDao.getSessionByLocalId(localId)

        if (session == null) {
            Log.e(TAG, "Session $localId not found in local DB.")
            return@withContext false
        }

        if (session.isSynced) {
            Log.d(TAG, "Session $localId is already synced.")
            return@withContext true
        }

        Log.d(TAG, "Starting sync for Session $localId...")

        val result = api.addAsync(session)

        when (result) {
            is NetworkResult.Success -> {
                val backendSession = result.data

                database.gpsSessionDao.updateBackendIdAndMarkSessionSynced(
                    localId = localId,
                    backendId = backendSession.id
                )
                Log.d(TAG, "Sync SUCCESS: Session $localId -> GUID ${backendSession.id}")
                return@withContext true
            }
            is NetworkResult.Error -> {
                val message = result.messages.joinToString("\n")
                Log.e(TAG, "First SYNC FAILED for localId $localId: ${message}")
                return@withContext false
            }
        }
    }

    suspend fun syncFinalSession(context: Context, localId: Int): Boolean = withContext(Dispatchers.IO) {
        val database = AppDatabase.getInstance(context)
        val api = GpsSessionService(context)

        var localSession = database.gpsSessionDao.getSessionByLocalId(localId)


        if (localSession == null) {
            Log.e(TAG, "Session $localId not found in local DB.")
            return@withContext false
        }

//        if (localSession.id.isEmpty()) {
//            Log.e(TAG, "Session $localId has no Backend GUID. Run 'syncStartedSession' first.")
//            return@withContext false
//        }

        if (!localSession.isSynced) {
            if (!syncStartedSession(context, localId)) {
                Log.d(TAG, "Session $localId failed to regular sync before final syncing.")
                return@withContext false
            }
            localSession = database.gpsSessionDao.getSessionByLocalId(localId)

            if (localSession == null || localSession.id.isEmpty()) {
                Log.e(TAG, "Reload failed or ID still empty.")
                return@withContext false
            }
            Log.d(TAG, "Session $localId was now regular synced before final sync.")
        }

        if (localSession.isFinalSynced) {
            Log.d(TAG, "Session $localId is already 'final synced'.")
            return@withContext true
        }

        val unsyncedLocations = database.gpsLocationDao.getUnsyncedLocationsForSession(localId)

        if (unsyncedLocations.isNotEmpty()) {
            Log.e(TAG, "Session has unsynced locations. Sync them before doing the final sync for this session.")
            return@withContext false
        }

        Log.d(TAG, "Starting final sync for Session $localId...")

        val result = api.getSessionAsync(localSession.id) // Get full session from backend via backend GUID

        when (result) {
            is NetworkResult.Success -> {
                val backendSession = result.data

                val sessionToUpdate = localSession.copy(
                    localId = localId,         // Critical: Preserves the Room Primary Key!

                    id = backendSession.id,
                    name = backendSession.name,
                    description = backendSession.description,
                    recordedAt = backendSession.recordedAt,
                    duration = backendSession.duration,
                    speed = backendSession.speed,
                    distance = backendSession.distance,
                    climb = backendSession.climb,
                    descent = backendSession.descent,

                    paceMin = backendSession.paceMin,
                    paceMax = backendSession.paceMax,

                    isSynced = true,
                    isFinalSynced = true,
                    gpsSessionTypeId = localSession.gpsSessionTypeId
                )

                database.gpsSessionDao.update(sessionToUpdate)

                Log.d(TAG, "Sync SUCCESS: Session $localId -> GUID ${backendSession.id}")
                return@withContext true
            }
            is NetworkResult.Error -> {
                val message = result.messages.joinToString("\n")
                Log.e(TAG, "Second SYNC FAILED for localId $localId: ${message}")
                return@withContext false
            }
        }
    }

    suspend fun syncLocationLive(context: Context, locationLocalId: Int, currentSessionBackendId: String): Boolean = withContext(Dispatchers.IO) {
        val database = AppDatabase.getInstance(context)
        val api = GpsLocationService(context)

        var localLocation = database.gpsLocationDao.getLocationByLocalId(locationLocalId)

        if (localLocation == null) {
            Log.e(TAG, "Session $locationLocalId not found in local DB.")
            return@withContext false
        }

        if (localLocation.isSynced) {
            Log.d(TAG, "Session $locationLocalId is already synced.")
            return@withContext true
        }

        Log.d(TAG, "Starting sync for Location $locationLocalId...")

        val result = api.addAsync(localLocation, currentSessionBackendId)

        when (result) {
            is NetworkResult.Success -> {
                val backendResult = result.data

                val locationToUpdate = localLocation.copy(
                    isSynced = true
                ) // Cannot set backend guid as backend never sends locations guid...

                database.gpsLocationDao.update(locationToUpdate)

                Log.d(TAG, "Sync SUCCESS: Location $locationLocalId")
                return@withContext true
            }
            is NetworkResult.Error -> {
                val message = result.messages.joinToString("\n")
                Log.e(TAG, "SYNC FAILED for localId $locationLocalId: ${message}")
                return@withContext false
            }
        }
    }

//    fun syncOnLogin(context: Context) {
//        val database = AppDatabase.getInstance(context)
//        val sessionApi = GpsLocationService(context)
//        val locationApi = GpsLocationService(context)
//
//        Log.d(TAG, "Starting 'on login' sync...")
//
//        val result = sessionApi.addAsync(localLocation, currentSessionBackendId)
//    }
}
