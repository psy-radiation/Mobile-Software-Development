package ua.kpi.geo.pw4

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import ua.kpi.geo.common.*
import android.Manifest.permission.*
import android.location.*
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.draw.clipToBounds
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Screen() }
    }
}

@Composable
fun Screen(model: SiteModel = viewModel()) {
    val sites by model.visible.collectAsStateWithLifecycle()
    val q by model.query.collectAsStateWithLifecycle()
    val type by model.type.collectAsStateWithLifecycle()
    val date by model.byDate.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    var map by rememberSaveable { mutableStateOf(false) }
    Station("Об’єкти станції") {
        Field("Пошук за назвою", q) { model.query.value = it }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (t in listOf("Усі", "Блок", "Насос"))
                FilterChip(type == t, { model.type.value = t }, label = { Text(t) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { map = !map }) { Text(if (map) "Список" else "Мапа") }
            TextButton(onClick = { model.byDate.value = !date }) { Text(if (date) "За датою ↓" else "За потужністю ↓") }
        }
        Text(error.ifEmpty { "Навчальні об’єкти • оновлення кожні 3 с" })
        if (sites.isEmpty()) Text("Збігів немає")
        if (map) SiteMap(sites) else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Ключ зберігає ідентичність картки під час сортування.
            items(sites, key = { it.name }) { site ->
                Card(Modifier.fillMaxWidth().clickable { model.query.value = site.name; map = true }) {
                    Column(Modifier.padding(16.dp)) {
                        Text("${site.name}   •   ${site.kw} кВт", style = MaterialTheme.typography.titleLarge)
                        Text("${site.type}    /    ${site.time}")
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.SiteMap(sites: List<Site>) {
    val context = LocalContext.current
    val manager = context.getSystemService(LocationManager::class.java)
    fun allowed() = context.checkSelfPermission(ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(allowed()) }
    var position by remember { mutableStateOf<GeoPoint?>(null) }
    var info by remember { mutableStateOf("Для GPS потрібен точний доступ") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = allowed()
        if (!granted) info = "Доступ відхилено. Мапа доступна без GPS."
    }
    val view = remember {
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            osmdroidBasePath = context.cacheDir
            osmdroidTileCache = context.cacheDir.resolve("tiles")
        }
        MapView(context).apply {
            setMultiTouchControls(true)
            controller.setZoom(8.5)
            controller.setCenter(GeoPoint(48.25,22.83))
        }
    }
    // Відписуємося від GPS, щойно користувач закриває мапу.
    DisposableEffect(granted) {
        val listener = object : LocationListener {
            override fun onLocationChanged(l: Location) {
                position = GeoPoint(l.latitude, l.longitude)
                info = "GPS активний"
            }
            override fun onProviderDisabled(provider: String) { info = "Увімкніть GPS" }
            override fun onProviderEnabled(provider: String) { info = "Пошук GPS…" }
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        if (granted) runCatching {
            info = if (manager.isProviderEnabled("gps")) "Пошук GPS…" else "Увімкніть GPS"
            manager.requestLocationUpdates("gps", 2000L, 5f, listener)
        }.onFailure { info = "GPS недоступний" }
        onDispose { manager.removeUpdates(listener) }
    }
    DisposableEffect(view) { view.onResume(); onDispose { view.onPause(); view.onDetach() } }
    TextButton(onClick = {
        if (!granted) permission.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
        else position?.let { view.controller.animateTo(it) }
    }) { Text(if (position == null) info else "Моя позиція") }
    AndroidView(factory = { view }, modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) { v ->
        val points = sites.map { Triple(it.name, GeoPoint(it.lat,it.lon), "${it.type}, ${it.kw} кВт") }.toMutableList()
        position?.let { points.add(Triple("Ви тут", it, "GPS")) }
        val old = v.overlays.filterIsInstance<Marker>().associateBy { it.title }
        v.overlays.removeAll(old.values.filter { m -> points.none { it.first == m.title } }.toSet())
        for ((name, point, note) in points) {
            val marker = old[name] ?: Marker(v).also { v.overlays.add(it) }
            marker.title = name
            marker.position = point
            marker.snippet = note
        }
        v.invalidate()
    }
    Text("© OpenStreetMap contributors", style = MaterialTheme.typography.labelMedium)
}

