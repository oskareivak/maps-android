package ee.oseiva.gmapapp

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.se.omapi.Session
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import ee.oseiva.gmapapp.dal.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@SuppressLint("MissingPermission")
class LocationService : Service() {
    companion object {
        const val NOTIFICATION_ID = 1234
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val ACTION_ADD_CP = "ACTION_ADD_CP"
        const val ACTION_ADD_WP = "ACTION_ADD_WP"
    }

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val scope = CoroutineScope(Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()

        val db = AppDatabase.getInstance(applicationContext)
        SessionRepository.setDatabase(db)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                SessionRepository.startSession()
                activateLocationUpdates()
                startForegroundService()
                observeRepository()
            }
            ACTION_STOP -> {
                SessionRepository.stopSession()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            ACTION_ADD_CP -> {
                SessionRepository.addCheckpoint()
                updateNotification()
            }
            ACTION_ADD_WP -> {
                SessionRepository.addWaypoint()
                updateNotification()
            }
        }
        return START_STICKY
    }

    private fun observeRepository() {
        scope.launch {
            SessionRepository.totalSessionDuration.collect { _ ->
                updateNotification()
            }
        }
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.forEach { location ->
                SessionRepository.processLocationUpdate(location)
            }
        }
    }

    private fun activateLocationUpdates() {
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000)
            .setMinUpdateIntervalMillis(1000)
            .build()
        fusedLocationClient
            .requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
    }

    private fun startForegroundService() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        if (!SessionRepository.isSessionOngoing.value) return

        val notification = buildNotification()
        try {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // Handle permission error
        }
    }

    private fun buildNotification(): Notification {
        val remoteViews = RemoteViews(packageName, R.layout.notification)

        val distTotal = SessionRepository.totalDistance.value
        val timeStr = SessionRepository.totalSessionDuration.value
        val distCp = SessionRepository.distanceFromCP.value
        val distCpDir = SessionRepository.distanceFromCPDirect.value
        val distWp = SessionRepository.distanceFromWP.value
        val distWpDir = SessionRepository.distanceFromWPDirect.value
        val sessionPace = SessionRepository.paceSinceSessionStart.value
        val CPPace = SessionRepository.paceSinceCP.value
        val WPPace = SessionRepository.paceSinceWP.value

        remoteViews.setTextViewText(R.id.tvTotalDist, "%.1f m".format(distTotal))
        remoteViews.setTextViewText(R.id.tvDuration, timeStr)
        remoteViews.setTextViewText(R.id.tvCpDist, "%.1f m".format(distCp))
        remoteViews.setTextViewText(R.id.tvCpDistDirect, "%.1f m".format(distCpDir))
        remoteViews.setTextViewText(R.id.tvWpDist, "%.1f m".format(distWp))
        remoteViews.setTextViewText(R.id.tvWpDistDirect, "%.1f m".format(distWpDir))
        remoteViews.setTextViewText(R.id.tvSessionPace, sessionPace)
        remoteViews.setTextViewText(R.id.tvCPPace, CPPace)
        remoteViews.setTextViewText(R.id.tvWPPace, WPPace)

        val intentCp = Intent(this, LocationService::class.java).apply {
            action = ACTION_ADD_CP
        }
        val pendingIntentCp = PendingIntent.getService(
            this, 1, intentCp, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        remoteViews.setOnClickPendingIntent(R.id.btnAddCp, pendingIntentCp)

        val intentWp = Intent(this, LocationService::class.java).apply {
            action = ACTION_ADD_WP
        }
        val pendingIntentWp = PendingIntent.getService(
            this, 2, intentWp, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        remoteViews.setOnClickPendingIntent(R.id.btnAddWp, pendingIntentWp)

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntentApp = PendingIntent.getActivity(
            this, 0, openAppIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, MainActivity.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setCustomContentView(remoteViews)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setContentIntent(pendingIntentApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    override fun onDestroy() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? = null
}