package ee.oseiva.gmapapp

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.health.connect.datatypes.ExerciseRoute
import android.location.Location
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import ee.oseiva.gmapapp.MainActivity.Companion.LOCATION_INTENT_ACTION
import ee.oseiva.gmapapp.MainActivity.Companion.LOCATION_INTENT_EXTRA_LOCATION
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Permissions are taken care of (or at least should be) in MainActivity.
@SuppressLint("MissingPermission")
class LocationService : Service() {
    companion object {
        private val TAG = this::class.java.declaringClass!!.simpleName
        const val NOTIFICATION_ID = 1234

        // Intents to control the service from the UI
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val ACTION_ADD_CP = "ACTION_ADD_CP"
        const val ACTION_ADD_WP = "ACTION_ADD_WP"
    }

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    // -- Session Data --
    private var isTracking = false
    private var sessionStartTime = 0L
    private var prevLocation: Location? = null

    private var totalDistance = 0f
    private var distanceSinceCP = 0f
    private var distanceSinceWP = 0f

    // -- Timer for Notification --
    private val handler = Handler(Looper.getMainLooper())
    private val notificationUpdater = object : Runnable {
        override fun run() {
            if (isTracking) {
                updateNotification() // Update the time on the lock screen
                handler.postDelayed(this, 1000) // Run again in 1 second
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
    }

    private val scope = CoroutineScope(Dispatchers.Main)

    // This method receives commands from MainActivity (Start, Stop, CP, WP)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                SessionRepository.startSession()
                // 2. Start collecting GPS (Implementation depends on your FusedLocationClient)
                activateLocationUpdates()

                // 3. Start Foreground Notification
                startForegroundService()

                // 4. Observe Repo for Notification Updates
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
        // Observe Duration to update notification every second
        scope.launch {
            SessionRepository.totalSessionDuration.collect { timeStr ->
                updateNotification(timeStr, SessionRepository.totalDistance.value)
            }
        }
    }

    // -- GPS Logic --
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
        fusedLocationClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
    }

    // -- Notification Logic --
    private fun startForegroundService() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(timeStr: String, distance: Float) {
        val remoteViews = RemoteViews(packageName, R.layout.notification)

        remoteViews.setTextViewText(R.id.tvTotalDist, "%.0f m".format(distance))
        remoteViews.setTextViewText(R.id.tvDuration, timeStr)
        // Access other repo values directly since we are in the same process
        remoteViews.setTextViewText(R.id.tvCpDist, "%.0f m".format(SessionRepository.distanceFromCP.value))
        remoteViews.setTextViewText(R.id.tvWpDist, "%.0f m".format(SessionRepository.distanceFromWP.value))

        val notification = NotificationCompat.Builder(this, MainActivity.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setCustomContentView(remoteViews)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
    }

    private fun updateNotification() {
        if (!isTracking) return
        val notification = buildNotification()
        try {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // Missing permission
        }
    }

    private fun buildNotification(): Notification {
        // 1. Prepare Custom Layout (RemoteViews)
        val remoteViews = RemoteViews(packageName, R.layout.notification)

        // Calculate Time
        val elapsed = SystemClock.elapsedRealtime() - sessionStartTime
        val h = (elapsed / 3600000).toInt()
        val m = (elapsed - h * 3600000) / 60000
        val s = (elapsed - h * 3600000 - m * 60000) / 1000
        val timeStr = String.format("%02d:%02d:%02d", h, m, s)

        // Bind Data to XML Views
        remoteViews.setTextViewText(R.id.tvTotalDist, "%.0f m".format(totalDistance))
        remoteViews.setTextViewText(R.id.tvDuration, timeStr)
        remoteViews.setTextViewText(R.id.tvCpDist, "%.0f m".format(distanceSinceCP))
        remoteViews.setTextViewText(R.id.tvWpDist, "%.0f m".format(distanceSinceWP))

        // 2. Intent to open App when tapped
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // 3. Build
        return NotificationCompat.Builder(this, MainActivity.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground) // Use your app icon here
            .setCustomContentView(remoteViews)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setContentIntent(pendingIntent)
            .setOngoing(true) // Sticky
            .setOnlyAlertOnce(true) // Quiet updates
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    override fun onDestroy() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        handler.removeCallbacks(notificationUpdater)
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? = null
}