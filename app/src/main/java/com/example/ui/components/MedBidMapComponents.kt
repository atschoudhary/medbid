package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ClinicalEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SurfaceTintSoft
import com.example.ui.theme.TealAccent
import com.example.util.LocationHelper
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

enum class MapPinKind {
    PHARMACY,
    CUSTOMER,
    RIDER,
    CITY_HUB
}

data class MapPinMarker(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val kind: MapPinKind
)

private object MedBidMapConfig {
    private const val PLACEHOLDER_TOKEN = "MY_MAPBOX_ACCESS_TOKEN"

    fun hasMapboxToken(): Boolean {
        val token = BuildConfig.MAPBOX_ACCESS_TOKEN.trim()
        return token.isNotBlank() && token != PLACEHOLDER_TOKEN
    }

    fun buildStyleJson(): String {
        val token = BuildConfig.MAPBOX_ACCESS_TOKEN.trim()
        return if (hasMapboxToken()) {
            """
            {
              "version": 8,
              "name": "Mapbox Streets",
              "sources": {
                "medbid-basemap": {
                  "type": "raster",
                  "tiles": [
                    "https://api.mapbox.com/styles/v1/mapbox/streets-v12/tiles/256/{z}/{x}/{y}@2x?access_token=$token"
                  ],
                  "tileSize": 256,
                  "attribution": "© Mapbox © OpenStreetMap"
                }
              },
              "layers": [
                {
                  "id": "medbid-basemap-layer",
                  "type": "raster",
                  "source": "medbid-basemap",
                  "minzoom": 0,
                  "maxzoom": 22
                }
              ]
            }
            """.trimIndent()
        } else {
            """
            {
              "version": 8,
              "name": "MedBid Streets",
              "sources": {
                "medbid-basemap": {
                  "type": "raster",
                  "tiles": [
                    "https://basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}@2x.png"
                  ],
                  "tileSize": 256,
                  "attribution": "© OpenStreetMap © CARTO"
                }
              },
              "layers": [
                {
                  "id": "medbid-basemap-layer",
                  "type": "raster",
                  "source": "medbid-basemap",
                  "minzoom": 0,
                  "maxzoom": 20
                }
              ]
            }
            """.trimIndent()
        }
    }
}

private const val SRC_ROUTE = "medbid-route-source"
private const val SRC_PHARMACY = "medbid-pharmacy-source"
private const val SRC_CUSTOMER = "medbid-customer-source"
private const val SRC_RIDER = "medbid-rider-source"

private const val LYR_ROUTE = "medbid-route-layer"
private const val LYR_PHARMACY_HALO = "medbid-pharmacy-halo"
private const val LYR_PHARMACY = "medbid-pharmacy-core"
private const val LYR_CUSTOMER_HALO = "medbid-customer-halo"
private const val LYR_CUSTOMER = "medbid-customer-core"
private const val LYR_RIDER_HALO = "medbid-rider-halo"
private const val LYR_RIDER = "medbid-rider-core"

@SuppressLint("ClickableViewAccessibility")
@Composable
fun MedBidMapboxSurface(
    centerLat: Double,
    centerLng: Double,
    zoom: Double = 13.0,
    markers: List<MapPinMarker> = emptyList(),
    routePoints: List<Pair<Double, Double>> = emptyList(),
    fitBoundsOnPoints: Boolean = false,
    interactive: Boolean = true,
    onMapTapped: ((Double, Double) -> Unit)? = null,
    modifier: Modifier = Modifier,
    overlayContent: @Composable BoxScope.() -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnMapTapped by rememberUpdatedState(onMapTapped)

    remember(context) {
        MapLibre.getInstance(context.applicationContext)
    }

    val mapView = remember(context) {
        MapView(context).apply {
            onCreate(null)
            setOnTouchListener { v, event ->
                if (interactive && (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE)) {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                }
                false
            }
        }
    }

    var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            mapInstance = map
            map.uiSettings.apply {
                isAttributionEnabled = false
                isLogoEnabled = false
                isCompassEnabled = interactive
                isScrollGesturesEnabled = interactive
                isZoomGesturesEnabled = interactive
                isTiltGesturesEnabled = false
                isRotateGesturesEnabled = false
            }
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(centerLat, centerLng))
                .zoom(zoom)
                .build()

            map.addOnMapClickListener { latLng ->
                currentOnMapTapped?.invoke(latLng.latitude, latLng.longitude)
                currentOnMapTapped != null
            }

            map.setStyle(Style.Builder().fromJson(MedBidMapConfig.buildStyleJson())) { style ->
                ensureMapLayers(style)
                updateMapData(style, markers, routePoints)
                styleReady = true
            }
        }
    }

    LaunchedEffect(mapInstance, styleReady, centerLat, centerLng, zoom, markers, routePoints, fitBoundsOnPoints) {
        val map = mapInstance ?: return@LaunchedEffect
        val style = map.style
        if (styleReady && style != null && style.isFullyLoaded) {
            updateMapData(style, markers, routePoints)
        }
        val boundCandidates = (markers.map { it.latitude to it.longitude } + routePoints).distinct()
        if (fitBoundsOnPoints && boundCandidates.size >= 2) {
            val builder = LatLngBounds.Builder()
            boundCandidates.forEach { (lat, lng) -> builder.include(LatLng(lat, lng)) }
            runCatching {
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 96))
            }.onFailure {
                map.animateCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder().target(LatLng(centerLat, centerLng)).zoom(zoom).build()
                    )
                )
            }
        } else {
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder().target(LatLng(centerLat, centerLng)).zoom(zoom).build()
                )
            )
        }
    }

    Box(
        modifier = modifier
            .background(SurfaceTintSoft)
    ) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )
        overlayContent()
    }
}

private fun ensureMapLayers(style: Style) {
    if (style.getSource(SRC_ROUTE) == null) {
        style.addSource(GeoJsonSource(SRC_ROUTE, FeatureCollection.fromFeatures(emptyArray())))
    }
    if (style.getSource(SRC_PHARMACY) == null) {
        style.addSource(GeoJsonSource(SRC_PHARMACY, FeatureCollection.fromFeatures(emptyArray())))
    }
    if (style.getSource(SRC_CUSTOMER) == null) {
        style.addSource(GeoJsonSource(SRC_CUSTOMER, FeatureCollection.fromFeatures(emptyArray())))
    }
    if (style.getSource(SRC_RIDER) == null) {
        style.addSource(GeoJsonSource(SRC_RIDER, FeatureCollection.fromFeatures(emptyArray())))
    }

    if (style.getLayer(LYR_ROUTE) == null) {
        style.addLayer(
            LineLayer(LYR_ROUTE, SRC_ROUTE).withProperties(
                PropertyFactory.lineColor("#0D9488"),
                PropertyFactory.lineWidth(4.0f),
                PropertyFactory.lineDasharray(arrayOf(2.0f, 1.5f)),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }

    addPinLayers(style, SRC_PHARMACY, LYR_PHARMACY_HALO, LYR_PHARMACY, "#0D9488")
    addPinLayers(style, SRC_CUSTOMER, LYR_CUSTOMER_HALO, LYR_CUSTOMER, "#059669")
    addPinLayers(style, SRC_RIDER, LYR_RIDER_HALO, LYR_RIDER, "#D97706")
}

private fun addPinLayers(
    style: Style,
    sourceId: String,
    haloId: String,
    coreId: String,
    hexColor: String
) {
    if (style.getLayer(haloId) == null) {
        style.addLayer(
            CircleLayer(haloId, sourceId).withProperties(
                PropertyFactory.circleColor("#FFFFFF"),
                PropertyFactory.circleRadius(10.5f),
                PropertyFactory.circleOpacity(0.95f)
            )
        )
    }
    if (style.getLayer(coreId) == null) {
        style.addLayer(
            CircleLayer(coreId, sourceId).withProperties(
                PropertyFactory.circleColor(hexColor),
                PropertyFactory.circleRadius(7.0f)
            )
        )
    }
}

private fun updateMapData(
    style: Style,
    markers: List<MapPinMarker>,
    routePoints: List<Pair<Double, Double>>
) {
    val routeFeature = if (routePoints.size >= 2) {
        val pts = routePoints.map { (lat, lng) -> Point.fromLngLat(lng, lat) }
        FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(pts)))
    } else {
        FeatureCollection.fromFeatures(emptyArray())
    }
    style.getSourceAs<GeoJsonSource>(SRC_ROUTE)?.setGeoJson(routeFeature)

    val pharmacyFeatures = markers
        .filter { it.kind == MapPinKind.PHARMACY || it.kind == MapPinKind.CITY_HUB }
        .map { Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)) }
    style.getSourceAs<GeoJsonSource>(SRC_PHARMACY)?.setGeoJson(FeatureCollection.fromFeatures(pharmacyFeatures))

    val customerFeatures = markers
        .filter { it.kind == MapPinKind.CUSTOMER }
        .map { Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)) }
    style.getSourceAs<GeoJsonSource>(SRC_CUSTOMER)?.setGeoJson(FeatureCollection.fromFeatures(customerFeatures))

    val riderFeatures = markers
        .filter { it.kind == MapPinKind.RIDER }
        .map { Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude)) }
    style.getSourceAs<GeoJsonSource>(SRC_RIDER)?.setGeoJson(FeatureCollection.fromFeatures(riderFeatures))
}

@Composable
fun MapboxSourceBadge(
    label: String = if (MedBidMapConfig.hasMapboxToken()) "Mapbox" else "Mapbox Ready",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.92f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(TealAccent)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = NavyPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun InteractiveLocationPinMapCard(
    title: String,
    subtitle: String,
    latitude: Double,
    longitude: Double,
    pinKind: MapPinKind,
    pinLabel: String,
    extraMarkers: List<MapPinMarker> = emptyList(),
    mapHeight: Dp = 200.dp,
    testTag: String = "interactive_pin_map",
    onLocationSelected: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var gpsNote by remember { mutableStateOf<String?>(null) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            scope.launch {
                val loc = LocationHelper.getCurrentLocation(context)
                if (loc != null) {
                    onLocationSelected(loc.latitude, loc.longitude)
                    gpsNote = "GPS pinned"
                } else {
                    gpsNote = "Tap anywhere on the map to adjust pin"
                }
            }
        } else {
            gpsNote = "Tap anywhere on the map to place your pin"
        }
    }

    val allMarkers = remember(latitude, longitude, pinKind, pinLabel, extraMarkers) {
        listOf(
            MapPinMarker(
                id = "active_pin",
                latitude = latitude,
                longitude = longitude,
                title = pinLabel,
                kind = pinKind
            )
        ) + extraMarkers
    }

    MedBidCard(modifier = Modifier.testTag(testTag)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = {
                    locationLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                    )
                },
                modifier = Modifier.testTag("${testTag}_gps_btn")
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = "Use current GPS", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("GPS")
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(mapHeight)
                .clip(RoundedCornerShape(16.dp))
        ) {
            MedBidMapboxSurface(
                centerLat = latitude,
                centerLng = longitude,
                zoom = 14.0,
                markers = allMarkers,
                interactive = true,
                onMapTapped = { lat, lng ->
                    gpsNote = null
                    onLocationSelected(lat, lng)
                },
                modifier = Modifier.fillMaxSize()
            ) {
                MapboxSourceBadge(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                    color = Color.White.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TouchApp,
                            contentDescription = null,
                            tint = TealAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = gpsNote ?: "Tap map to move pin • ${"%.4f".format(latitude)}, ${"%.4f".format(longitude)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MapLegendStrip(
    showPharmacy: Boolean = true,
    showCustomer: Boolean = true,
    showRider: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showPharmacy) {
            LegendDot(color = TealAccent, icon = Icons.Filled.LocalPharmacy, label = "Pharmacy")
        }
        if (showCustomer) {
            LegendDot(color = ClinicalEmerald, icon = Icons.Filled.LocationOn, label = "Customer")
        }
        if (showRider) {
            LegendDot(color = AmberWarning, icon = Icons.Filled.TwoWheeler, label = "Rider")
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun MapBackdropOverlayGradient(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.08f),
                    MaterialTheme.colorScheme.background.copy(alpha = 0.85f)
                )
            )
        )
    )
}
