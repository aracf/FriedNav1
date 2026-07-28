package com.fle.friednav

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Arrangement
import java.io.File
import java.io.FileOutputStream
import org.osmdroid.mapsforge.MapsForgeTileProvider
import org.osmdroid.mapsforge.MapsForgeTileSource
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.osmdroid.tileprovider.tilesource.ITileSource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.fle.friednav.data.CemeteryFilter
import com.fle.friednav.data.ContractFilter
import com.fle.friednav.data.GraveItem
import com.fle.friednav.data.MainViewModel
import com.fle.friednav.data.MaintenanceFilter
import com.fle.friednav.ui.theme.FriedNavTheme
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.views.overlay.MapEventsOverlay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        AndroidGraphicFactory.createInstance(application)
        enableEdgeToEdge()
        setContent {
            FriedNavTheme {
                FriedNavApp()
            }
        }
    }
}

@Composable
fun FriedNavApp() {
    val navController = rememberNavController()
    val viewModel: MainViewModel = viewModel()

    NavHost(navController = navController, startDestination = "login") {
        composable("login") {
            LoginScreen(onLoginSuccess = { navController.navigate("main") })
        }
        composable("main") {
            MainScreen(
                viewModel = viewModel,
                onOpenSettings = { navController.navigate("settings") }
            )
        }
        composable("settings") {
            SettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
//friednav
@Composable
fun LoginScreen(onLoginSuccess: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        androidx.compose.material3.TextField(value = username, onValueChange = { username = it }, label = { Text("Username") })
        androidx.compose.material3.TextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        Button(onClick = onLoginSuccess, modifier = Modifier.padding(16.dp)) {
            Text("Login")
        }
    }
}

@Composable
fun MainScreen(viewModel: MainViewModel, onOpenSettings: () -> Unit) {
    val graves by viewModel.graves.collectAsState()
    val visibleGraves by viewModel.visibleGraves.collectAsState()
    val context = LocalContext.current
    var selectedGrave by remember { mutableStateOf<GraveItem?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Row(modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        ) {
            // Map (2/3)
            Box(modifier = Modifier.weight(2f)) {
                val isOfflineMode by viewModel.isOfflineMode.collectAsState()
                OSMView(
                    graves = graves,
                    selectedGrave = selectedGrave,
                    isOfflineMode = isOfflineMode,
                    onGraveClick = { selectedGrave = it },
                    onViewportChanged = { minLat, maxLat, minLon, maxLon ->
                        viewModel.updateVisibleGraves(minLat, maxLat, minLon, maxLon)
                    }
                )
            }
            // List (1/3)
            Column(modifier = Modifier
                .weight(1f)
                .padding(8.dp)) {
                Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Settings")
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn {
                    items(visibleGraves) { grave ->
                        GraveListItem(
                            grave = grave,
                            onClick = { selectedGrave = grave },
                            onUpdateLocation = {
                                // Dummy location update for now - in real app, get from location provider
                                viewModel.updateGraveLocation(grave.id, 52.5, 13.4)
                            }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun OSMView(
    graves: List<GraveItem>,
    selectedGrave: GraveItem?,
    isOfflineMode: Boolean,
    onGraveClick: (GraveItem) -> Unit,
    onViewportChanged: (Double, Double, Double, Double) -> Unit
) {
    val context = LocalContext.current
    val mapView = remember {
        MapView(context).apply {
            setMultiTouchControls(true)
            controller.setZoom(19.0)
            
            val receiver = object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false
                override fun longPressHelper(p: GeoPoint?): Boolean = false
            }
            overlays.add(MapEventsOverlay(receiver))
            
            addMapListener(object : org.osmdroid.events.MapListener {
                override fun onScroll(event: org.osmdroid.events.ScrollEvent?): Boolean {
                    updateViewport()
                    return true
                }

                override fun onZoom(event: org.osmdroid.events.ZoomEvent?): Boolean {
                    updateViewport()
                    return true
                }
                
                private fun updateViewport() {
                    val box = boundingBox
                    onViewportChanged(box.latSouth, box.latNorth, box.lonWest, box.lonEast)
                }
            })
        }
    }

    val locationOverlay = remember {
        MyLocationNewOverlay(GpsMyLocationProvider(context), mapView).apply {
            enableMyLocation()
            enableFollowLocation()
        }
    }

    // One-time initialization for map overlays and file copying
    LaunchedEffect(Unit) {
        if (!mapView.overlays.contains(locationOverlay)) {
            mapView.overlays.add(locationOverlay)
        }

        // Copy offline map file if it doesn't exist (only once)
        try {
            val mapFile = File(context.cacheDir, "rheinland_pfalz.map")
            if (!mapFile.exists()) {
                val resId = context.resources.getIdentifier("rheinland_pfalz", "raw", context.packageName)
                if (resId != 0) {
                    context.resources.openRawResource(resId).use { input ->
                        FileOutputStream(mapFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = Modifier.fillMaxSize(),
        update = { view ->
            // Handle Tile Source
            if (isOfflineMode) {
                try {
                    val mapFile = File(context.cacheDir, "rheinland_pfalz.map")
                    if (mapFile.exists()) {
                        val tileSource = MapsForgeTileSource.createFromFiles(arrayOf(mapFile))
                        if (view.tileProvider !is MapsForgeTileProvider) {
                            val forgeProvider = MapsForgeTileProvider(
                                org.osmdroid.tileprovider.util.SimpleRegisterReceiver(context),
                                tileSource,
                                null
                            )
                            view.setTileProvider(forgeProvider)
                        }
                    } else {
                        view.setTileSource(TileSourceFactory.MAPNIK)
                    }
                } catch (e: Exception) {
                    view.setTileSource(TileSourceFactory.MAPNIK)
                }
            } else {
                if (view.tileProvider is MapsForgeTileProvider) {
                    view.setTileSource(TileSourceFactory.MAPNIK)
                }
            }

            // Sync Markers
            // Remove old markers (keep locationOverlay and event overlay)
            val markersToRemove = view.overlays.filterIsInstance<Marker>()
            view.overlays.removeAll(markersToRemove)

            // Add new markers
            graves.forEach { grave ->
                if (grave.latitude != null && grave.longitude != null) {
                    val marker = Marker(view)
                    marker.position = GeoPoint(grave.latitude, grave.longitude)
                    marker.title = grave.name
                    marker.subDescription = "${grave.cemetery} - ${grave.department}"
                    
                    if (selectedGrave?.id == grave.id) {
                        marker.showInfoWindow()
                    }

                    marker.setOnMarkerClickListener { m, _ ->
                        onGraveClick(grave)
                        m.showInfoWindow()
                        true
                    }
                    view.overlays.add(marker)
                }
            }
            view.invalidate()
        }
    )
}

@Composable
fun GraveListItem(grave: GraveItem, onClick: () -> Unit, onUpdateLocation: () -> Unit) {
    Column(modifier = Modifier
        .fillMaxWidth()
        .clickable { onClick() }
        .padding(8.dp)
    ) {
        Text(text = grave.name, style = MaterialTheme.typography.titleMedium)
        Text(text = "${grave.cemetery}, ${grave.department}", style = MaterialTheme.typography.bodySmall)
        Text(text = "Contract: ${grave.contractType}, Care: ${grave.maintenanceType}", style = MaterialTheme.typography.bodySmall)
        if (grave.latitude == null || grave.longitude == null) {
            Text(text = "Location missing!", color = MaterialTheme.colorScheme.error)
            Button(onClick = onUpdateLocation) {
                Text("Set current location")
            }
        } else {
            Text(text = "Lat: ${grave.latitude}, Lon: ${grave.longitude}", style = MaterialTheme.typography.bodySmall)
        }
        Text(text = "${grave.date} ${grave.time}", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun SettingsScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val contractFilter by viewModel.contractFilter.collectAsState()
    val maintenanceFilter by viewModel.maintenanceFilter.collectAsState()
    val cemeteryFilter by viewModel.cemeteryFilter.collectAsState()
    val isOfflineMode by viewModel.isOfflineMode.collectAsState()

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.importGraves(it) }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = onBack) {
                    Text("Back")
                }
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = if (isOfflineMode) "Offline Map" else "Online Map")
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Switch(
                        checked = isOfflineMode,
                        onCheckedChange = { viewModel.setOfflineMode(it) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Friedhof Filter:", style = MaterialTheme.typography.titleLarge)
                    SortOption(
                        label = "Alle",
                        selected = cemeteryFilter == CemeteryFilter.ALL,
                        onClick = { viewModel.setCemeteryFilter(CemeteryFilter.ALL) }
                    )
                    SortOption(
                        label = "Hauptfriedhof",
                        selected = cemeteryFilter == CemeteryFilter.HAUPTFRIEDHOF,
                        onClick = { viewModel.setCemeteryFilter(CemeteryFilter.HAUPTFRIEDHOF) }
                    )
                    SortOption(
                        label = "Mundenheim",
                        selected = cemeteryFilter == CemeteryFilter.MUNDENHEIM,
                        onClick = { viewModel.setCemeteryFilter(CemeteryFilter.MUNDENHEIM) }
                    )
                    SortOption(
                        label = "Friesenheim",
                        selected = cemeteryFilter == CemeteryFilter.FRIESENHEIM,
                        onClick = { viewModel.setCemeteryFilter(CemeteryFilter.FRIESENHEIM) }
                    )
                    SortOption(
                        label = "Ruchheim",
                        selected = cemeteryFilter == CemeteryFilter.RUCHHEIM,
                        onClick = { viewModel.setCemeteryFilter(CemeteryFilter.RUCHHEIM) }
                    )
                    SortOption(
                        label = "Maudach",
                        selected = cemeteryFilter == CemeteryFilter.MAUDACH,
                        onClick = { viewModel.setCemeteryFilter(CemeteryFilter.MAUDACH) }
                    )
                    SortOption(
                        label = "Oppau",
                        selected = cemeteryFilter == CemeteryFilter.OPPAU,
                        onClick = { viewModel.setCemeteryFilter(CemeteryFilter.OPPAU) }
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Vertragsart Filter:", style = MaterialTheme.typography.titleLarge)
                    SortOption(
                        label = "Alle",
                        selected = contractFilter == ContractFilter.ALL,
                        onClick = { viewModel.setContractFilter(ContractFilter.ALL) }
                    )
                    SortOption(
                        label = "Vertrag",
                        selected = contractFilter == ContractFilter.VERTRAG,
                        onClick = { viewModel.setContractFilter(ContractFilter.VERTRAG) }
                    )
                    SortOption(
                        label = "DGV",
                        selected = contractFilter == ContractFilter.DGV,
                        onClick = { viewModel.setContractFilter(ContractFilter.DGV) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Pflegeart Filter:", style = MaterialTheme.typography.titleLarge)
                    SortOption(
                        label = "Alle",
                        selected = maintenanceFilter == MaintenanceFilter.ALL,
                        onClick = { viewModel.setMaintenanceFilter(MaintenanceFilter.ALL) }
                    )
                    SortOption(
                        label = "Grabpflege",
                        selected = maintenanceFilter == MaintenanceFilter.GRABPFLEGE,
                        onClick = { viewModel.setMaintenanceFilter(MaintenanceFilter.GRABPFLEGE) }
                    )
                    SortOption(
                        label = "Giessservice",
                        selected = maintenanceFilter == MaintenanceFilter.GIESSSERVICE,
                        onClick = { viewModel.setMaintenanceFilter(MaintenanceFilter.GIESSSERVICE) }
                    )
                }
                
                // Empty column to maintain grid balance
                Column(modifier = Modifier.weight(1f)) {}
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(16.dp))

            Text(text = "Datenverwaltung:", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = { launcher.launch("text/*") }
            ) {
                Text("CSV Datei importieren")
            }
            Text(
                text = "Wähle eine CSV-Datei aus deinem Download-Ordner aus.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp)
            )

            // Additional spacer to ensure content is well above the nav bar even at the end of scroll
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun SortOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = label, modifier = Modifier.padding(start = 8.dp))
    }
}