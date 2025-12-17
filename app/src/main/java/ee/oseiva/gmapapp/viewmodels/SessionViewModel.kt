package ee.oseiva.gmapapp.viewmodels

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import ee.oseiva.gmapapp.SessionRepository
import ee.oseiva.gmapapp.dal.AppDatabase
import ee.oseiva.gmapapp.domain.GpsSessionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList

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
    var showStartSessionDialog by mutableStateOf(false)
    var keepMapOnUserLocation by mutableStateOf(true)

    var isCompassVisible by mutableStateOf(true)


    // UI Events call Repository methods
    fun startSession(context: Context, formName: String, formDescription: String, gpsSessionTypeId: String) = SessionRepository.startSession(context, formName, formDescription, gpsSessionTypeId)
    fun stopSession(context: Context) = SessionRepository.stopSession(context)
    fun addCheckpoint(context: Context) = SessionRepository.addCheckpoint(context)
    fun addWaypoint() = SessionRepository.addWaypoint()
    fun resetData() = SessionRepository.resetData()

    fun startConfirmDialog() {
        showConfirmStopDialog = true
    }
    fun dismissConfirmDialog() {
        showConfirmStopDialog = false
    }

    fun startSessionDialog() {
        showStartSessionDialog = true
    }
    fun dismissSessionDialog() {
        showStartSessionDialog = false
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

    fun getSessionTypes(context: Context): Flow<List<GpsSessionType>> {
        val sessionTypeDao = AppDatabase.Companion.getInstance(context).gpsSessionTypeDao

        // 💡 RETURN THE FLOW
        return sessionTypeDao.getAll()
    }
}