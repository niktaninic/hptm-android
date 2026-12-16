package cloud.nikt.hptm.ui

import android.graphics.Color as AColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import org.maplibre.android.module.http.HttpRequestUtil
import cloud.nikt.hptm.server.POI
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/**
 * traffic tiles (/map/traffic) need auth - MapLibre fetches them with OkHttp, so we add the device token
 * only to requests for those tiles on our server. set once per process.
 */
private var httpReady = false
private fun authorizeTrafficTiles() {
    if (httpReady) return
    httpReady = true
    HttpRequestUtil.setOkHttpClient(
        OkHttpClient.Builder().addInterceptor { chain ->
            val r = chain.request()
            val server = AppModel.account.server
            val token = AppModel.account.token
            if (token != null && r.url.encodedPath.startsWith("/map/traffic/") && server.contains(r.url.host)) {
                chain.proceed(r.newBuilder().header("Authorization", token).build())
            } else chain.proceed(r)
        }.build(),
    )
}

/**
 * MapLibre tile cache: the default 50 MB is too little for driving around a country. tile urls contain the map version
 * (the server allows a year of caching), so areas seen once load instantly, even without signal.
 */
private var cacheReady = false
private fun biggerTileCache(ctx: android.content.Context) {
    if (cacheReady) return
    cacheReady = true
    OfflineManager.getInstance(ctx).setMaximumAmbientCacheSize(300L * 1024 * 1024, null)
}

/**
 * map from our server (MapLibre, versioned vector tiles from /map/tiles, dark or light style - or CARTO tiles
 * when the server has no map): route line, trail, the mock position arrow and signs. while driving the camera follows the arrow.
 */
@Composable
fun RideMap(
    line: List<List<Double>>,
    position: Pair<Double, Double>?,
    heading: Float,
    modifier: Modifier = Modifier,
    /** driven part (different colour) */
    done: List<List<Double>> = emptyList(),
    /** traffic (TomTom via the server) */
    traffic: Boolean = false,
    /** lights, signs, rail crossings along the route */
    poi: List<POI> = emptyList(),
    /** route and arrow colour (accent from settings) */
    accent: Int = AColor.rgb(255, 198, 26),
    /** position: arrow (with heading) or dot */
    marker: String = "arrow",
) {
    val ctx = LocalContext.current
    val style = "${AppModel.account.server.trimEnd('/')}/map/style/${if (AppModel.darkMap) "dark" else "light"}.json"
    val view = remember {
        MapLibre.getInstance(ctx)
        authorizeTrafficTiles()
        biggerTileCache(ctx)
        MapView(ctx).apply { onCreate(null) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var ready by remember { mutableStateOf<Style?>(null) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> {}
            }
        }
        lifecycle.addObserver(obs)
        view.onStart(); view.onResume()
        onDispose { lifecycle.removeObserver(obs); view.onPause(); view.onStop(); view.onDestroy() }
    }

    LaunchedEffect(view) {
        view.getMapAsync { m ->
            m.uiSettings.isAttributionEnabled = true
            m.uiSettings.isLogoEnabled = false
            m.cameraPosition = CameraPosition.Builder().target(LatLng(52.1, 19.4)).zoom(5.0).build()
            map = m
        }
    }

    // style (and switching dark ↔ light): the route and position layers have to be added again
    LaunchedEffect(map, style, accent, marker) {
        val m = map ?: return@LaunchedEffect
        ready = null
        m.setStyle(Style.Builder().fromUri(style)) { s ->
            val w = Expression.interpolate(Expression.linear(), Expression.zoom(), Expression.stop(6, 3f), Expression.stop(12, 5f), Expression.stop(16, 8f))
            val wc = Expression.interpolate(Expression.linear(), Expression.zoom(), Expression.stop(6, 6f), Expression.stop(12, 9f), Expression.stop(16, 13f))
            s.addSource(GeoJsonSource("route"))
            s.addLayer(LineLayer("route-casing", "route").withProperties(
                PropertyFactory.lineColor(AColor.BLACK), PropertyFactory.lineWidth(wc), PropertyFactory.lineOpacity(0.55f),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND), PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            ))
            s.addLayer(LineLayer("route", "route").withProperties(
                PropertyFactory.lineColor(accent), PropertyFactory.lineWidth(w),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND), PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            ))
            s.addSource(GeoJsonSource("route-done"))
            s.addLayer(LineLayer("route-done", "route-done").withProperties(
                PropertyFactory.lineColor(AColor.rgb(99, 179, 255)), PropertyFactory.lineWidth(w),
                PropertyFactory.lineDasharray(arrayOf(1f, 1.6f)), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ))
            // signs: from zoom 10, some hide when crowded
            for (k in listOf("signal", "stop", "give_way", "crossing", "rail", "camera")) s.addImage(k, Signs.bitmap(k))
            s.addSource(GeoJsonSource("poi"))
            s.addLayer(SymbolLayer("poi", "poi").withProperties(
                PropertyFactory.iconImage(Expression.get("kind")),
                PropertyFactory.iconSize(Expression.interpolate(Expression.linear(), Expression.zoom(), Expression.stop(10, 0.2f), Expression.stop(14, 0.3f), Expression.stop(17, 0.38f))),
                PropertyFactory.iconAllowOverlap(Expression.step(Expression.zoom(), Expression.literal(false), Expression.stop(14, true))),
            ).apply { minZoom = 10f })
            s.addSource(GeoJsonSource("position"))
            s.addImage("arrow", if (marker == "dot") Signs.dot(accent) else Signs.arrow(accent))
            s.addLayer(SymbolLayer("position", "position").withProperties(
                PropertyFactory.iconImage("arrow"), PropertyFactory.iconSize(0.45f),
                PropertyFactory.iconRotate(Expression.get("heading")), PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true), PropertyFactory.iconIgnorePlacement(true),
            ))
            ready = s
        }
    }

    // route line
    LaunchedEffect(ready, line) {
        val s = ready ?: return@LaunchedEffect
        val src = s.getSourceAs<GeoJsonSource>("route") ?: return@LaunchedEffect
        if (line.size >= 2) {
            src.setGeoJson(LineString.fromLngLats(line.map { Point.fromLngLat(it[1], it[0]) }))
            if (position == null) {
                val b = LatLngBounds.Builder().includes(line.map { LatLng(it[0], it[1]) }).build()
                map?.animateCamera(CameraUpdateFactory.newLatLngBounds(b, 60))
            }
        } else src.setGeoJson(FeatureCollection.fromFeatures(emptyList<Feature>()))
    }

    // trail - the driven part
    LaunchedEffect(ready, done) {
        val s = ready ?: return@LaunchedEffect
        val src = s.getSourceAs<GeoJsonSource>("route-done") ?: return@LaunchedEffect
        if (done.size >= 2) src.setGeoJson(LineString.fromLngLats(done.map { Point.fromLngLat(it[1], it[0]) }))
        else src.setGeoJson(FeatureCollection.fromFeatures(emptyList<Feature>()))
    }

    // traffic under the route, tiles refreshed every 2 minutes
    LaunchedEffect(ready, traffic) {
        val s = ready ?: return@LaunchedEffect
        fun remove() {
            s.getLayer("traffic")?.let { s.removeLayer(it) }
            s.getSource("traffic")?.let { s.removeSource(it) }
        }
        remove()
        if (!traffic) return@LaunchedEffect
        val dark = if (AppModel.darkMap) 1 else 0
        while (true) {
            remove()
            val url = "${AppModel.account.server.trimEnd('/')}/map/traffic/{z}/{x}/{y}?dark=$dark&t=${System.currentTimeMillis() / 120_000}"
            s.addSource(RasterSource("traffic", TileSet("2.2.0", url).apply { minZoom = 5f; maxZoom = 18f }, 256))
            s.addLayerBelow(RasterLayer("traffic", "traffic").withProperties(PropertyFactory.rasterOpacity(0.9f)), "route-casing")
            delay(120_000)
        }
    }

    // signs along the route
    LaunchedEffect(ready, poi) {
        val s = ready ?: return@LaunchedEffect
        val src = s.getSourceAs<GeoJsonSource>("poi") ?: return@LaunchedEffect
        src.setGeoJson(FeatureCollection.fromFeatures(poi.map { p ->
            Feature.fromGeometry(Point.fromLngLat(p.lon, p.lat)).apply { addStringProperty("kind", p.kind) }
        }))
    }

    // position arrow + camera following it
    LaunchedEffect(ready, position, heading) {
        val s = ready ?: return@LaunchedEffect
        val src = s.getSourceAs<GeoJsonSource>("position") ?: return@LaunchedEffect
        if (position != null) {
            src.setGeoJson(Feature.fromGeometry(Point.fromLngLat(position.second, position.first)).apply { addNumberProperty("heading", heading) })
            val m = map ?: return@LaunchedEffect
            val zoom = m.cameraPosition.zoom.coerceAtLeast(14.0)
            m.animateCamera(CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder().target(LatLng(position.first, position.second)).zoom(zoom).bearing(heading.toDouble()).build(),
            ), 900)
        } else src.setGeoJson(FeatureCollection.fromFeatures(emptyList<Feature>()))
    }

    AndroidView(factory = { view }, modifier = modifier)
}
