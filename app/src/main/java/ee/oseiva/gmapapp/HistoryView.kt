package ee.oseiva.gmapapp

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ee.oseiva.gmapapp.domain.GpsSession
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import ee.oseiva.gmapapp.utility.TrackProcessor.bitmapDescriptorFromVector
import ee.oseiva.gmapapp.utility.TrackProcessor.processLocations
import ee.oseiva.gmapapp.utility.TrackProcessor.speedToColor
import ee.oseiva.gmapapp.viewmodels.HistoryViewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.Role
import com.google.maps.android.compose.rememberMarkerState
import com.google.maps.android.compose.rememberUpdatedMarkerState

@Composable
fun HistoryView(
    vm: HistoryViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAuth: () -> Unit
) {
    val sessions by vm.getAllSessions().collectAsState()

    val expandedSessionId = vm.expandedSessionId

    val showEditDialog = vm.showEditDialog
    val sessionToEdit = vm.sessionToEdit

    val showSyncingSettings = vm.showSyncingSettings

    val showTrackView = vm.showTrackView
    val sessionToView = vm.sessionToView

    val context = LocalContext.current

    var gpxToWrite by remember { mutableStateOf<String?>(null) }

    val saveGpxLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/gpx+xml")
        ) { uri ->
            uri?.let {
                context.contentResolver.openOutputStream(it)?.use { stream ->
                    stream.write(gpxToWrite!!.toByteArray())
                }
                gpxToWrite = null
            }
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Button(
            onClick = onNavigateBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Back")
        }
        Button(
            onClick = onNavigateToAuth,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Account")
        }
        Button(
            onClick = { vm.startSyncSettings() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Sync settings")
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (!showTrackView) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items = sessions, key = { it.localId }) { session ->

                    // Determine if this specific card is expanded
                    val isExpanded = expandedSessionId == session.localId

                    SessionCard(
                        session = session,
                        isExpanded = isExpanded,
                        onCardClick = {
                            vm.toggleExpandedSession(session.localId)
                        },
                        onDeleteClick = { vm.deleteSession(session) },
                        onMapClick = {
                            vm.startTrackView(session)
                        },
                        onEditClick = {
                            vm.startEdit(session)
                        },
                        onExportClick = {
                            vm.exportSession(session.localId) { fileName, gpx ->
                                gpxToWrite = gpx
                                saveGpxLauncher.launch(fileName)
                            }
                        }
                    )
                }
            }
        }

        if (showTrackView && sessionToView != null) {
            TrackView(
                session = sessionToView!!,
                onDismiss = {
                    vm.dismissTrackView()
                },
                vm = vm
            )
        }
    }
    if (showEditDialog && sessionToEdit != null) {
        EditSessionDialog(
            session = sessionToEdit!!,
            onDismiss = {
                vm.dismissEdit()
            },
            onSave = { newName, newDescription ->
                vm.updateSessionDetails(sessionToEdit!!.localId, newName, newDescription)
            }
        )
    }
    if (showSyncingSettings) {
        EditSyncingSettingsDialog(
            initialSelection = vm.getSyncingSetting(),
            onDismiss = {
                vm.dismissSyncSettings()
            },
            onSave = { savedOption ->
                vm.updateSyncingSettings(savedOption)
            }
        )
    }
}

@Composable
fun TrackView(session: GpsSession, onDismiss: () -> Unit, vm: HistoryViewModel) {

    val context = LocalContext.current
    val pathLocations =
        vm.getPathLocationsForSession(session.localId).collectAsState(initial = emptyList())
    val checkPoints =
        vm.getCPLocationsForSession(session.localId).collectAsState(initial = emptyList())

    val mapPoints = processLocations(pathLocations.value)


    val defaultLocation = LatLng(
        pathLocations.value.firstOrNull()?.latitude ?: 59.43696079999999,
        pathLocations.value.firstOrNull()?.longitude ?: 24.7535746
    )

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLocation, 15f)
    }

    LaunchedEffect(pathLocations.value) {
        if (pathLocations.value.isNotEmpty()) {
            val boundsBuilder = LatLngBounds.builder()
            pathLocations.value.forEach { boundsBuilder.include(LatLng(it.latitude, it.longitude)) }
            val bounds = boundsBuilder.build()

            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngBounds(
                    bounds,
                    100
                )
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(
                myLocationButtonEnabled = false
            )
        ) {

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
                val start = mapPoints.firstOrNull()?.latLng
                val finish = mapPoints.lastOrNull()?.latLng

                if (start != null) {
                    // 💡 Use rememberMarkerState keyed to the 'start' position
                    val startMarkerState = rememberUpdatedMarkerState(position = start)
                    Marker(
                        state = startMarkerState,
                        title = "Start",
                        icon = bitmapDescriptorFromVector(context, R.drawable.ic_start_flag),
                        anchor = Offset(0.125f, 1.0f)
                    )
                }

                if (finish != null) {
                    // 💡 Use rememberMarkerState keyed to the 'finish' position
                    val finishMarkerState = rememberUpdatedMarkerState(position = finish)
                    Marker(
                        state = finishMarkerState,
                        title = "Finish",
                        icon = bitmapDescriptorFromVector(context, R.drawable.ic_finish_flag),
                        anchor = Offset(0.125f, 1.0f)
                    )
                }
            }

            checkPoints.value.forEach { cp ->
                Marker(
                    state = MarkerState(position = LatLng(cp.latitude, cp.longitude)),
                    title = "CP",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                )
            }
        }

        Button(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        ) {
            Text("Close")
        }
    }
}


@Composable
fun SessionCard(
    session: GpsSession,
    isExpanded: Boolean,
    onCardClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onMapClick: () -> Unit,
    onExportClick: () -> Unit,
    onEditClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
            .clickable { onCardClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${"%.1f".format(session.distance ?: 0.0)} m",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray
                    )
                }

                Button(
                    onClick = onMapClick
                ) {
                    Text("Show Track")
                }
            }

            if (isExpanded) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                DetailRow("Recorded at:", session.recordedAt)
                DetailRow("Duration:", "${session.duration ?: 0} s")
                DetailRow("Speed:", "${"%.2f".format(session.speed ?: 0.0)} m/s")
                DetailRow("Climb:", "${"%.2f".format(session.climb ?: 0.0)} m")
                DetailRow("Descent:", "${"%.2f".format(session.descent ?: 0.0)} m")
                DetailRow("Pace min:", "${"%.2f".format(session.paceMin ?: 0.0)} m/s")
                DetailRow("Pace max:", "${"%.2f".format(session.paceMax ?: 0.0)} m/s")
                DetailRow("Description:", session.description)
                DetailRow("SessionTypeId:", session.gpsSessionTypeId) // TODO: remove or replace with session type name later

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = onDeleteClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Red,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Text("Delete")
                    }
                    Button(
                        onClick = onEditClick
                    ) {
                        Text("Edit")
                    }
                    Button(
                        onClick = onExportClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF673AB7),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Export")
                    }
                }
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
        Text(text = value, style = MaterialTheme.typography.bodySmall, maxLines = 2)
    }
}

@Composable
fun EditSessionDialog(
    session: GpsSession,
    onDismiss: () -> Unit,
    onSave: (newName: String, newDescription: String) -> Unit
) {
    var nameInput by remember { mutableStateOf(session.name) }
    var descriptionInput by remember { mutableStateOf(session.description) }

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
                onSave(nameInput, descriptionInput)
                onDismiss()
            }) {
                Text("Save")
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
fun EditSyncingSettingsDialog(
    initialSelection: Int,
    onDismiss: () -> Unit,
    // onSave now sends back an Int (1, 2, or 3)
    onSave: (selection: Int) -> Unit
) {
    var selectedOption by remember { mutableIntStateOf(initialSelection) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Syncing Frequency") },
        text = {
            // selectableGroup is good for accessibility
            Column(Modifier.selectableGroup()) {
                SyncOptionRow(
                    label = "Real-time Syncing",
                    selected = (selectedOption == 1),
                    onClick = { selectedOption = 1 }
                )
                SyncOptionRow(
                    label = "Sync every 10 seconds",
                    selected = (selectedOption == 2),
                    onClick = { selectedOption = 2 }
                )
                SyncOptionRow(
                    label = "Sync every 30 seconds",
                    selected = (selectedOption == 3),
                    onClick = { selectedOption = 3 }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(selectedOption)
                onDismiss()
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SyncOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null // null because the Row handles the click
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}