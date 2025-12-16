@file:OptIn(ExperimentalMaterial3Api::class)

package ee.oseiva.gmapapp

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import ee.oseiva.gmapapp.ui.theme.GMapAppTheme
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import ee.oseiva.gmapapp.dal.AppDatabase
import ee.oseiva.gmapapp.domain.GpsSessionType
import ee.oseiva.gmapapp.utility.TrackProcessor.processLocationsLive
import ee.oseiva.gmapapp.utility.TrackProcessor.speedToColor
import ee.oseiva.gmapapp.viewmodel.AuthViewModel
import ee.oseiva.gmapapp.viewmodels.HistoryViewModel
import ee.oseiva.gmapapp.viewmodels.SessionViewModel
import ee.oseiva.gmapapp.utility.SyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object {
        private val TAG = this::class.java.declaringClass!!.simpleName
        const val NOTIFICATION_CHANNEL_ID = "default channel"
        const val LOCATION_INTENT_ACTION = "ee.taltech.gmapapp.location"
        const val LOCATION_INTENT_EXTRA_LOCATION = "location"
    }

    private val db by lazy {
        AppDatabase.getInstance(applicationContext)
    }

    private val sessionVm by viewModels<SessionViewModel>()
    private val historyVm by viewModels<HistoryViewModel>()
    private val authVm by viewModels<AuthViewModel>()


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        createNotificationChannel()
        SessionRepository.setDatabase(db)

        CoroutineScope(Dispatchers.IO).launch {
            SyncManager.runGlobalCleanupAndSync(applicationContext)
        }

        setContent {
            GMapAppTheme {
                val navController = rememberNavController()

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "map", // Start on the Map
                        modifier = Modifier.padding(innerPadding)
                    ) {

                        composable("map") {
                            PermissionCheckView(
                                vm = sessionVm,
                                onOptionsClick = {
                                    // When "Options" is clicked, go to history
                                    navController.navigate("history")
                                }
                            )
                        }

                        composable("history") {
                            HistoryView(
                                vm = historyVm,
                                onNavigateBack = {
                                    navController.popBackStack()
                                },
                                onNavigateToAuth = {
                                    navController.navigate("auth")
                                }
                            )
                        }

                        composable("auth") {
                            AuthView(
                                vm = authVm,
                                onNavigateBack = {
                                    navController.popBackStack()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            "Default channel",
            NotificationManager.IMPORTANCE_LOW
        );
        channel.description = "Default channel for gmap app"
        channel.setSound(null, null)
        var notificationManager: NotificationManager =
            getSystemService(NOTIFICATION_SERVICE)
                    as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionCheckView(
    vm: SessionViewModel,
    onOptionsClick: () -> Unit,
    modifier: Modifier = Modifier
) {

    val permissionStates = rememberMultiplePermissionsState(
        listOf(
            Manifest.permission.INTERNET,
            Manifest.permission.ACCESS_NETWORK_STATE,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.FOREGROUND_SERVICE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.FOREGROUND_SERVICE,

            )
    )

    // TODO: deal with revoked permissions
    if (permissionStates.allPermissionsGranted) {
        // Launch the service, has 5 sec to turn into fg service.
//        val context = LocalContext.current
//        val serviceIntent = Intent(context.applicationContext, LocationService::class.java)
//        context.startForegroundService(serviceIntent)

        MapView(vm, onOptionsClick = onOptionsClick, modifier)
    } else {
        Column(
            modifier = modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Please grant permissions!")
            Button(onClick = {
                permissionStates.launchMultiplePermissionRequest()
            }) {
                Text("Grant permissions")
            }
        }
    }
}

@Composable
fun CompassView(isVisible: Boolean, onToggle: () -> Unit) {

    Box(
        modifier = Modifier
            .size(70.dp)
            .clickable {
                onToggle()
            },
        contentAlignment = Alignment.Center
    ) {
        if (isVisible) {
            val context = LocalContext.current
            val sensorManager = remember {
                context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            }
            val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

            var azimuth by remember { mutableStateOf(0f) }

            DisposableEffect(Unit) {
                val listener = object : SensorEventListener {
                    val rotationMatrix = FloatArray(9)
                    val orientationAngles = FloatArray(3)

                    override fun onSensorChanged(event: SensorEvent?) {
                        if (event?.sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                            SensorManager.getOrientation(rotationMatrix, orientationAngles)
                            val az = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                            azimuth = (az + 360) % 360
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }

                sensorManager.registerListener(
                    listener,
                    rotationSensor,
                    SensorManager.SENSOR_DELAY_UI
                )

                onDispose {
                    sensorManager.unregisterListener(listener)
                }
            }
            Image(
                painter = painterResource(id = R.drawable.ic_compass_circle),
                contentDescription = "Compass background",
                modifier = Modifier
                    .fillMaxSize()
            )

            Image(
                painter = painterResource(id = R.drawable.ic_compass_arrow),
                contentDescription = "Compass arrow",
                modifier = Modifier
                    .fillMaxSize(0.8f)
                    .graphicsLayer(
                        rotationZ = -azimuth
                    )
            )
        }
    }
}

@Composable
fun SmallButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .padding(2.dp)
            .height(36.dp),
        contentPadding = PaddingValues(
            horizontal = 8.dp,
            vertical = 0.dp
        )
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@SuppressLint("MissingPermission")
@Composable
fun MapView(vm: SessionViewModel, onOptionsClick: () -> Unit, modifier: Modifier = Modifier) {
    val defaultLocation = LatLng(59.39544842790086, 24.66412190495401)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLocation, 15f)
    }

    val showConfirmStopDialog = vm.showConfirmStopDialog
    val showSessionStartDialog = vm.showStartSessionDialog
    val keepMapOnUserLocation = vm.keepMapOnUserLocation
    val isCompassVisible = vm.isCompassVisible

    var isMapLoaded by remember { mutableStateOf(false) }

    val isSessionOngoing = vm.sessionOngoing.collectAsState().value

    val context = LocalContext.current
    val fusedLocationClient by remember {
        mutableStateOf(
            LocationServices.getFusedLocationProviderClient(
                context
            )
        )
    }



    if (isMapLoaded && keepMapOnUserLocation) {
        fusedLocationClient.lastLocation.addOnSuccessListener { lastLocation ->
            lastLocation?.let {
                cameraPositionState.move(
                    CameraUpdateFactory.newLatLng(
                        LatLng(
                            lastLocation.latitude,
                            lastLocation.longitude
                        )
                    )
                )
            }
        }
    }

    val location = vm.currentLocation.collectAsState(initial = null)
    if (location.value != null && isMapLoaded && keepMapOnUserLocation) {
        cameraPositionState.move(
            CameraUpdateFactory.newLatLng(
                LatLng(
                    location.value!!.latitude,
                    location.value!!.longitude
                )
            )
        )
    }

    val configuration = LocalConfiguration.current

//    val isTablet = configuration.smallestScreenWidthDp >= 600

    //    =============== LANDSCAPE MODE: ===============
    if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        val insets = WindowInsets.safeDrawing.asPaddingValues()

        Row(modifier = Modifier.fillMaxSize()) { // might have to change to modifier, if Modifier causes problems

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                GoogleMap(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                    cameraPositionState = cameraPositionState,
                    onMapLoaded = { isMapLoaded = true },
                    properties = MapProperties(
                        isMyLocationEnabled = true
                    ),
                    uiSettings = MapUiSettings(
                        myLocationButtonEnabled = true
                    )
                ) {
                    val mapPoints = processLocationsLive(vm.pathPoints.collectAsState().value)

                    if (mapPoints.size > 1) {
                        // Loop through segments from the second point onwards (i=1)
                        for (i in 1 until mapPoints.size) {
                            val startPoint = mapPoints[i - 1]
                            val endPoint = mapPoints[i]

                            // Calculate color based on speed of the segment end point
                            val segmentColor = speedToColor(endPoint.speedMps)

                            Polyline(
                                points = listOf(startPoint.latLng, endPoint.latLng),
                                color = segmentColor,
                                width = 8f
                            )
                        }
                    }

                    vm.checkpoints.collectAsState().value.forEach { cp ->
                        Marker(
                            state = MarkerState(position = LatLng(cp.latitude, cp.longitude)),
                            title = "CP",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                        )
                    }

                    vm.waypoint.collectAsState().value?.let { wp ->
                        Marker(
                            state = MarkerState(position = LatLng(wp.latitude, wp.longitude)),
                            title = "WP",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE)
                        )
                    }
                }
                if (!isMapLoaded) {
                    Box(
                        modifier = modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            Column(
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
                    .padding(
                        end = insets.calculateRightPadding(LayoutDirection.Ltr)    // ← ADD THIS
                    ),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                )
                {
                    if (keepMapOnUserLocation) {
                        SmallButton(
                            text = "Unlock map",
                            onClick = {
                                vm.stopKeepingMapCentered()
                            }
                        )
                    } else {
                        SmallButton(
                            text = "Lock map",
                            onClick = {
                                vm.startKeepingMapCentered()
                            }
                        )
                    }
                    SmallButton(
                        text = "Reset",
                        onClick = {
                            vm.resetData()
                        },
                        enabled = !isSessionOngoing
                    )
                    SmallButton(
                        text = "Options",
                        onClick = { onOptionsClick() })

                    CompassView(
                        isCompassVisible,
                        onToggle = vm::toggleCompassVisibility,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Top
                ) {
                    // SECTION 1 - Session / Start / Stop
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!isSessionOngoing) {
                            Button(
                                onClick = {
                                    vm.startSessionDialog()
                                }
                            ) { Text("Start") }
                        } else {
                            Button(
                                onClick = {
                                    vm.startConfirmDialog()
                                }
                            ) { Text("Stop") }
                        }
                        Text("%.1f m".format(vm.totalDistance.collectAsState().value))     // total distance
                        Text(vm.totalSessionDuration.collectAsState().value)      // total time
                        Text(vm.paceSinceSessionStart.collectAsState().value)     // pace
                    }

                    // SECTION 2 - Checkpoint
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(
                            onClick = {
                                if (isSessionOngoing && location.value != null) {
                                    vm.addCheckpoint(context)

                                    // Tell Service to reset CP distance
                                    val intent = Intent(context, LocationService::class.java)
                                    intent.action = LocationService.ACTION_ADD_CP
                                    context.startService(intent)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4285F4),
                                contentColor = Color.White
                            ),
                            enabled = isSessionOngoing
                        ) { Text("CP") }
                        Text("%.1f m".format(vm.distanceFromCP.collectAsState().value))       // distance from CP
                        Text("%.1f m".format(vm.distanceFromCPDirect.collectAsState().value))       // direct line distance from CP
                        Text(vm.paceSinceCP.collectAsState().value)
                    }

                    // SECTION 3 - Waypoint (replaces previous)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(
                            onClick = {
                                if (isSessionOngoing && location.value != null) {
                                    vm.addWaypoint()

                                    // Tell Service to reset WP distance
                                    val intent = Intent(context, LocationService::class.java)
                                    intent.action = LocationService.ACTION_ADD_WP
                                    context.startService(intent)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF9800),
                                contentColor = Color.White
                            ),
                            enabled = isSessionOngoing
                        ) { Text("WP") }
                        Text("%.1f m".format(vm.distanceFromWP.collectAsState().value))       // distance from WP
                        Text("%.1f m".format(vm.distanceFromWPDirect.collectAsState().value))        // direct line distance from WP
                        Text(vm.paceSinceWP.collectAsState().value)     // pace since WP
                    }
                }
            }

        }
    }
//    =============== PORTRAIT MODE: ===============
    else {
        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            )
            {
                if (keepMapOnUserLocation) {
                    Button(
                        onClick = {
                            vm.stopKeepingMapCentered()
                        }
                    ) {
                        Text("Unlock map")
                    }
                } else {
                    Button(
                        onClick = {
                            vm.startKeepingMapCentered()
                        }
                    ) {
                        Text("Lock map")
                    }
                }
                Button(
                    onClick = {
                        vm.resetData()
                    },
                    enabled = !isSessionOngoing
                ) {
                    Text("Reset")
                }
                Button(
                    onClick = {
                        onOptionsClick()
                    }
                ) {
                    Text("Options")
                }
                CompassView(
                    isCompassVisible,
                    onToggle = vm::toggleCompassVisibility,
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                GoogleMap(
                    modifier = modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    onMapLoaded = { isMapLoaded = true },
                    properties = MapProperties(
                        isMyLocationEnabled = true
                    ),
                    uiSettings = MapUiSettings(
                        myLocationButtonEnabled = true
                    )
                ) {

                    val mapPoints = processLocationsLive(vm.pathPoints.collectAsState().value)

                    if (mapPoints.size > 1) {
                        // Loop through segments from the second point onwards (i=1)
                        for (i in 1 until mapPoints.size) {
                            val startPoint = mapPoints[i - 1]
                            val endPoint = mapPoints[i]

                            // Calculate color based on speed of the segment end point
                            val segmentColor = speedToColor(endPoint.speedMps)

                            Polyline(
                                points = listOf(startPoint.latLng, endPoint.latLng),
                                color = segmentColor,
                                width = 8f
                            )
                        }
                    }

                    vm.checkpoints.collectAsState().value.forEach { cp ->
                        Marker(
                            state = MarkerState(position = LatLng(cp.latitude, cp.longitude)),
                            title = "CP",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                        )
                    }

                    vm.waypoint.collectAsState().value?.let { wp ->
                        Marker(
                            state = MarkerState(position = LatLng(wp.latitude, wp.longitude)),
                            title = "WP",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE)
                        )
                    }
                }
                if (!isMapLoaded) {
                    Box(
                        modifier = modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            Row(
                modifier = Modifier
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = 0.dp,
                        bottom = 12.dp
                    )
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // SECTION 1 - Session / Start / Stop
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!isSessionOngoing) {
                        Button(
                            onClick = {
                                vm.startSessionDialog()
                            }
                        ) { Text("Start") }
                    } else {
                        Button(
                            onClick = {
                                vm.startConfirmDialog()
                            }
                        ) { Text("Stop") }
                    }
                    Text("%.1f m".format(vm.totalDistance.collectAsState().value))     // total distance
                    Text(vm.totalSessionDuration.collectAsState().value)      // total time
                    Text(vm.paceSinceSessionStart.collectAsState().value)     // pace
                }

                // SECTION 2 - Checkpoint
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(
                        onClick = {
                            if (isSessionOngoing && location.value != null) {
                                vm.addCheckpoint(context)

                                // Tell Service to reset CP distance
                                val intent = Intent(context, LocationService::class.java)
                                intent.action = LocationService.ACTION_ADD_CP
                                context.startService(intent)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF4285F4),
                            contentColor = Color.White
                        ),
                        enabled = isSessionOngoing
                    ) { Text("CP") }
                    Text("%.1f m".format(vm.distanceFromCP.collectAsState().value))       // distance from CP
                    Text("%.1f m".format(vm.distanceFromCPDirect.collectAsState().value))       // direct line distance from CP
                    Text(vm.paceSinceCP.collectAsState().value)     // pace since CP
                }

                // SECTION 3 - Waypoint (replaces previous)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(
                        onClick = {
                            if (isSessionOngoing && location.value != null) {
                                vm.addWaypoint()

                                // Tell Service to reset WP distance
                                val intent = Intent(context, LocationService::class.java)
                                intent.action = LocationService.ACTION_ADD_WP
                                context.startService(intent)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF9800),
                            contentColor = Color.White
                        ),
                        enabled = isSessionOngoing
                    ) { Text("WP") }
                    Text("%.1f m".format(vm.distanceFromWP.collectAsState().value))       // distance from WP
                    Text("%.1f m".format(vm.distanceFromWPDirect.collectAsState().value))        // direct line distance from WP
                    Text(vm.paceSinceWP.collectAsState().value)     // pace since WP
                }
            }
        }
    }
    if (showSessionStartDialog) {
        SessionStartDialog(
            onDismiss = {
                vm.dismissSessionDialog()
            },
            onSubmit = { formName, formDescription, gpsSessionTypeId ->
                vm.startSession(context, formName, formDescription, gpsSessionTypeId)
                val intent = Intent(context, LocationService::class.java)
                intent.action = LocationService.ACTION_START
                context.startForegroundService(intent)
            },
        )
    }
    if (showConfirmStopDialog) {
        StopSessionDialog(
            onDismiss = {
                vm.dismissConfirmDialog()
            },
            onStop = {
                vm.stopSession(context)
                val intent = Intent(context, LocationService::class.java)
                intent.action = LocationService.ACTION_STOP
                context.startService(intent)
            }
        )
    }
}

@Composable
fun SessionStartDialog(
    onDismiss: () -> Unit,
    onSubmit: (formName: String, formDescription: String, gpsSessionTypeId: String) -> Unit
) {
    var nameInput by remember { mutableStateOf("") }
    var descriptionInput by remember { mutableStateOf("") }

    var expanded by remember { mutableStateOf(false) }

    // Mock Data (Replace this with data from ViewModel/DB later)
    val sessionTypes = listOf(
        GpsSessionType(
            id = "00000000-0000-0000-0000-000000000001",
            name = "Running - easy",
            description = "Easy normal running-jogging",
            paceMin = 360,
            paceMax = 600
        ),
        GpsSessionType(
            id = "00000000-0000-0000-0000-000000000002",
            name = "Running",
            description = "Running",
            paceMin = 300,
            paceMax = 420
        ),
        GpsSessionType(
            id = "00000000-0000-0000-0000-000000000003",
            name = "Orienteering - easy",
            description = "Orienteering easy mode - training",
            paceMin = 360,
            paceMax = 720
        ),
        GpsSessionType(
            id = "00000000-0000-0000-0000-000000000004",
            name = "Orienteering - competition",
            description = "Orienteering competition",
            paceMin = 300,
            paceMax = 540
        ),
        GpsSessionType(
            id = "00000000-0000-0000-0000-000000000005",
            name = "Bicycle - easy",
            description = "Bicycle easy mode - training",
            paceMin = 180,
            paceMax = 360
        ),
        GpsSessionType(
            id = "00000000-0000-0000-0000-000000000006",
            name = "Bicycle - competition",
            description = "Bicycle competition",
            paceMin = 120,
            paceMax = 300
        )
    )
    // Default to the first item (or null if you prefer "Select..." state)
    var selectedType by remember { mutableStateOf(sessionTypes.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Session Details") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Name") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
                // 2. Dropdown / Select
                // We use ExposedDropdownMenuBox for the standard Material Design look
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    OutlinedTextField(
                        value = selectedType.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Activity Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )

                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        sessionTypes.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.name) },
                                onClick = {
                                    selectedType = type
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = descriptionInput,
                    onValueChange = { descriptionInput = it },
                    label = { Text("Description") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSubmit(nameInput, descriptionInput, selectedType.id)
                onDismiss()
            }) {
                Text("Start session")
            }
        },
        dismissButton = {
            Button(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun StopSessionDialog(
    onDismiss: () -> Unit,
    onStop: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("End session?") },
        text = { Text("Are you sure you wish to end this session?") },
        confirmButton = {
            Button(
                onClick = {
                    onStop()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Red,
                    contentColor = Color.White
                ),
            ) {
                Text("End session")
            }
        },
        dismissButton = {
            Button(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

//@Preview(showBackground = true)
//@Composable
//fun GreetingPreview() {
//    GMapAppTheme {
//        Greeting("Android")
//    }
//}