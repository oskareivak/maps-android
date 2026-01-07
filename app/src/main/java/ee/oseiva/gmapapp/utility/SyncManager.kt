package ee.oseiva.gmapapp.utility

import android.content.Context
import android.util.Log
import androidx.compose.runtime.collectAsState
import ee.oseiva.gmapapp.SessionRepository
import ee.oseiva.gmapapp.api.GpsLocationService
import ee.oseiva.gmapapp.api.GpsLocationTypeService
import ee.oseiva.gmapapp.api.GpsSessionService
import ee.oseiva.gmapapp.api.GpsSessionTypeService
import ee.oseiva.gmapapp.api.NetworkResult
import ee.oseiva.gmapapp.dal.AppDatabase
import ee.oseiva.gmapapp.viewmodels.SessionViewModel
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
    suspend fun syncStartedSession(context: Context, localId: Int): Boolean =
        withContext(Dispatchers.IO) {
            if (!User.isLoggedIn(context) || !Network.isInternetAvailable(context)) {
                return@withContext false
            }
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
                    Log.e(TAG, "First SYNC FAILED for localId $localId:\n ${message}")
                    Log.e(TAG, "Error Status: ${result.statusCode}")
                    return@withContext false
                }
            }
        }

    suspend fun syncFinalSession(context: Context, localId: Int): Boolean =
        withContext(Dispatchers.IO) {
            if (!User.isLoggedIn(context) || !Network.isInternetAvailable(context)) {
                return@withContext false
            }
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
                Log.e(
                    TAG,
                    "Session $localId has unsynced locations. Sync them before doing the final sync for this session."
                )
                return@withContext false
            }

            Log.d(TAG, "Starting final sync for Session $localId...")

            val result =
                api.getSessionAsync(localSession.id) // Get full session from backend via backend GUID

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

    suspend fun syncLocationLive(
        context: Context,
        locationLocalId: Int,
        currentSessionBackendId: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (!User.isLoggedIn(context) || !Network.isInternetAvailable(context)) {
            return@withContext false
        }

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

    suspend fun deleteSessionsThatAreMarkedDeleted(context: Context) {
        if (!User.isLoggedIn(context) || !Network.isInternetAvailable(context)) {
            return
        }

        val database = AppDatabase.getInstance(context)
        val sessionApi = GpsSessionService(context)
        val locationApi = GpsLocationService(context)

        val toDelete = database.gpsSessionDao.getSessionsWhichAreMarkedDeleted()

        for (session in toDelete) {
            val result = sessionApi.deleteAsync(session.id)

            when (result) {
                is NetworkResult.Success -> {

                    database.gpsSessionDao.delete(session)

                    Log.i(TAG, "Deleting session was successful!")
                }

                is NetworkResult.Error -> {
                    if (result.statusCode == 404) {
                        database.gpsSessionDao.delete(session)
                    }
                    val message = result.messages.joinToString("\n")
                    Log.d(TAG, "Deleting session FAILED: ${message}")
                }
            }
        }
    }

    suspend fun sendUnsyncedLocationsForSession(
        context: Context,
        sessionId: Int,
        backEndSessionId: String
    ) {
        if (!User.isLoggedIn(context) || !Network.isInternetAvailable(context)) {
            return
        }

        val database = AppDatabase.getInstance(context)
        val locationApi = GpsLocationService(context)


        val locationsToSend = database.gpsLocationDao.getUnsyncedLocationsForSession(sessionId)

        Log.i(TAG, "Is locationstosend empty? ${locationsToSend.isEmpty()}")


        for (location in locationsToSend) {
            val result = locationApi.addAsync(location, backEndSessionId)

            when (result) {
                is NetworkResult.Success -> {
//                    val locationToUpdate = location.copy(
//                        isSynced = true
//                    ) // Cannot set backend guid as backend never sends locations guid...
//
//                    database.gpsLocationDao.update(locationToUpdate)
                    database.gpsLocationDao.markLocationSynced(location.localId)


                    Log.i(TAG, "Syncing location ${location.localId} was successful!")
                }

                is NetworkResult.Error -> {
                    val message = result.messages.joinToString("\n")
                    Log.d(TAG, "Syncing session FAILED: ${message}")
                }
            }
        }
    }

    suspend fun getLocationTypes(context: Context) {
        if (!Network.isInternetAvailable(context)) {
            return
        }

        val database = AppDatabase.getInstance(context)
        val locationTypeApi = GpsLocationTypeService(context)

        val result = locationTypeApi.getAllAsync()

        when (result) {
            is NetworkResult.Success -> {
                val backendResult = result.data

                for (item in backendResult) {
                    database.gpsLocationTypeDao.upsertViaBackendId(item)
                }

                Log.d(TAG, "Successfully updated locationtypes.")
            }

            is NetworkResult.Error -> {
                val message = result.messages.joinToString("\n")
                Log.e(TAG, "Updating FAILED for locationtypes:\n ${message}")
            }
        }
    }

    suspend fun getSessionTypes(context: Context) {
        if (!Network.isInternetAvailable(context)) {
            return
        }

        val database = AppDatabase.getInstance(context)
        val sessionTypeApi = GpsSessionTypeService(context)

        val result = sessionTypeApi.getAllAsync()

        when (result) {
            is NetworkResult.Success -> {
                val backendResult = result.data

                for (item in backendResult) {
                    database.gpsSessionTypeDao.upsertViaBackendId(item)
                }

                Log.d(TAG, "Successfully updated sessiontypes.")
            }

            is NetworkResult.Error -> {
                val message = result.messages.joinToString("\n")
                Log.e(TAG, "Updating FAILED for sessiontypes:\n ${message}")
            }
        }
    }

    suspend fun runSessionAndLocationSync(context: Context) = withContext(Dispatchers.IO) {
        if (!User.isLoggedIn(context) || !Network.isInternetAvailable(context)) {
            return@withContext
        }
        val database = AppDatabase.getInstance(context)

        // Task 2: Ensure all sessions have GUIDs first
        val unsyncedSessions = database.gpsSessionDao.getUnsyncedSessions()
        for (session in unsyncedSessions) {
            if (!session.isSynced) {
                syncStartedSession(context, session.localId)
            }
        }

        // Task 3 & 4: Process everything that needs finalizing
        val finalUnSyncedSessions = database.gpsSessionDao.getFinalUnsyncedSessions()
        for (session in finalUnSyncedSessions) {
            val freshSession = database.gpsSessionDao.getSessionByLocalId(session.localId)

            if (freshSession == null || freshSession.id.isEmpty()) continue

            // Sync locations
            val unsyncedLocations = database.gpsLocationDao.getUnsyncedLocationsForSession(session.localId)
            if (unsyncedLocations.isNotEmpty()) {
                sendUnsyncedLocationsForSession(context, session.localId, freshSession.id)
            }

            // Final sync only if locations are now cleared and session stopped
            val remainingLocations = database.gpsLocationDao.getUnsyncedLocationsForSession(freshSession.localId)
            if (remainingLocations.isEmpty() && !SessionRepository.isSessionOngoing.value) {
                syncFinalSession(context, session.localId)
            }
        }
    }

    suspend fun runEditedSessionsSync(context: Context) = withContext(Dispatchers.IO) {
        if (!User.isLoggedIn(context) || !Network.isInternetAvailable(context)) {
            return@withContext
        }
        val database = AppDatabase.getInstance(context)

        val editedSessions = database.gpsSessionDao.getSessionsToUpdateInBackend()

        val sessionApi = GpsSessionService(context)

        for (editedSession in editedSessions) {
            val result = sessionApi.updateAsync(editedSession)

            when (result) {
                is NetworkResult.Success -> {
                    val backendResult = result.data
                    database.gpsSessionDao.markNotEdited(editedSession.localId)
                    Log.d(TAG, "Successfully sent updated session (with backend GUID ${editedSession.id}) to backend. Result below:\n ${backendResult}.")
                }

                is NetworkResult.Error -> {
                    val message = result.messages.joinToString("\n")
                    Log.e(TAG, "FAILED to update session in backend:\n ${message}")
                }
            }
        }



        // TODO: finish this implementation and implement usage of this function in histyoryviewmodel
    }

    suspend fun runGlobalCleanupAndSync(context: Context) = withContext(Dispatchers.IO) {
        // 1. Task - delete sessions (and locations) that are marked deleted
        deleteSessionsThatAreMarkedDeleted(context)

        // 2., 3. & 4. Tasks
        runSessionAndLocationSync(context)

        // 5. Task - Update edited sessions in backend
        runEditedSessionsSync(context)

        // 6. Task - Upsert types
        getLocationTypes(context)
        getSessionTypes(context)
    }
}
