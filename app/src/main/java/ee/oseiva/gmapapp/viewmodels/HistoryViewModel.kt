package ee.oseiva.gmapapp.viewmodels

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ee.oseiva.gmapapp.api.AccountService
import ee.oseiva.gmapapp.api.GpsLocationService
import ee.oseiva.gmapapp.api.GpsSessionService
import ee.oseiva.gmapapp.api.NetworkResult
import ee.oseiva.gmapapp.dal.AppDatabase
import ee.oseiva.gmapapp.domain.GpsLocation
import ee.oseiva.gmapapp.domain.GpsSession
import ee.oseiva.gmapapp.export.GpxExporter
import ee.oseiva.gmapapp.utility.Network
import ee.oseiva.gmapapp.utility.SyncManager
import ee.oseiva.gmapapp.utility.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) :
    AndroidViewModel(application) { // androidViewModel is in use to get access to 'application' context

    private val sessionDao = AppDatabase.Companion.getInstance(application).gpsSessionDao
    private val locationDao = AppDatabase.Companion.getInstance(application).gpsLocationDao
    private val locationTypeDao = AppDatabase.Companion.getInstance(application).gpsLocationTypeDao

    private val context: Context = application
    private val gpsSessionService = GpsSessionService(context)
    private val gpsLocationService = GpsLocationService(context)

    private val sharedPreferences = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)


    private val exporter = GpxExporter()

    private val TAG = "HistoryViewModel"


    var expandedSessionId by mutableStateOf<Int?>(null)
    var showEditDialog by mutableStateOf(false)

    var showSyncingSettings by mutableStateOf(false)
    var sessionToEdit by mutableStateOf<GpsSession?>(null)
    var showTrackView by mutableStateOf(false)
    var sessionToView by mutableStateOf<GpsSession?>(null)

    fun toggleExpandedSession(sessionId: Int) {
        expandedSessionId = if (expandedSessionId == sessionId) null else sessionId
    }

    fun startEdit(session: GpsSession) {
        sessionToEdit = session
        showEditDialog = true
    }
    fun dismissEdit() {
        showEditDialog = false
        sessionToEdit = null
    }

    fun startSyncSettings() {
        showSyncingSettings = true
    }
    fun dismissSyncSettings() {
        showSyncingSettings = false
    }

    fun startTrackView(session: GpsSession) {
        sessionToView = session
        showTrackView = true
    }
    fun dismissTrackView() {
        showTrackView = false
        sessionToView = null
    }

    // Sessions
    fun getAllSessions(): StateFlow<List<GpsSession>> {
        return sessionDao.getAll()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Companion.WhileSubscribed(5000),
                initialValue = emptyList()
            )
    }

    fun updateSessionDetails(sessionId: Int, newName: String, newDescription: String) {
        viewModelScope.launch(Dispatchers.IO) {
            sessionDao.updateNameAndDescription(sessionId, newName, newDescription)
            sessionDao.markEdited(sessionId)

            if (Network.isInternetAvailable(context) && User.isLoggedIn(context)) {
                val editedSession = sessionDao.getByLocalId(sessionId)
                val result = gpsSessionService.updateAsync(editedSession)

                when (result) {
                    is NetworkResult.Success -> {
                        sessionDao.markNotEdited(sessionId)
                        Log.d(TAG, "Editing session SUCCESS in backend (with backend GUID ${editedSession.id}).")
                    }
                    is NetworkResult.Error -> {
                        val message = result.messages.joinToString("\n")
                        Log.e(TAG, "Editing session failed in backend. Details below:\n$message")
                    }
                }
            }
        }
    }

    fun deleteSession(session: GpsSession) {
        viewModelScope.launch(Dispatchers.IO) {
            sessionDao.markDeleted(session.localId)
            if (Network.isInternetAvailable(context) && User.isLoggedIn(context)) {

                val result = gpsSessionService.deleteAsync(session.id)

                when (result) {
                    is NetworkResult.Success -> {
                        sessionDao.delete(session)
                        Log.d(TAG, "Deleting session SUCCESS.")
                    }
                    is NetworkResult.Error -> {
                        val message = result.messages.joinToString("\n")
                        Log.e(TAG, "Deleting session failed in backend, wont yet permanently delete it from device. Details:\n$message")
                    }
                }
            }
            sessionDao.delete(session)
        }
    }

    // Locations
    fun getPathLocationsForSession(id: Int): Flow<List<GpsLocation>> {
        return locationDao.getPathLocationsForSession(id)
    }

    fun getCPLocationsForSession(sessionId: Int): Flow<List<GpsLocation>> {
        return locationDao.getCPLocationsForSession(sessionId)
    }

    fun exportSession(
        sessionLocalId: Int,
        onReady: (fileName: String, gpx: String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val session = sessionDao.getByLocalId(sessionLocalId)
            val locations = locationDao.getLocationsForSessionList(sessionLocalId)

            val locationTypes = locationTypeDao.getAllList()
                .associateBy { it.id }

            val gpx = exporter.export(
                session = session,
                locations = locations,
                resolveLocationType = { typeId: String ->
                    locationTypes[typeId]?.name ?: "LOC"
                }
            )

            launch(Dispatchers.Main) {
                onReady("${session.name}.gpx", gpx)
            }
        }
    }

    fun updateSyncingSettings(chosenSetting: Int) {
        val syncSetting = sharedPreferences.getInt("_syncSetting", 1)

        if (syncSetting != chosenSetting) {
            sharedPreferences.edit().apply {
                putInt("_syncSetting", chosenSetting)
                commit()
            }
        }
    }

    fun getSyncingSetting(): Int {
        return sharedPreferences.getInt("_syncSetting", 1)
    }
}