package ua.kpi.geo.pw6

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
import android.app.ActivityManager
import android.app.Application
import android.content.Intent
import android.os.BatteryManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import kotlinx.coroutines.*
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Screen() }
    }
}

data class Log(val rows: List<Sample> = emptyList(), val files: List<File> = emptyList(), val info: String = "")
data class Resources(val cpu: Float = 0f, val ram: Float = 0f, val battery: Int = -1)

class StationModel(app: Application) : AndroidViewModel(app) {
    private val archive = Archive(app)
    val log = MutableStateFlow(Log())
    @OptIn(ExperimentalCoroutinesApi::class)
    private val worker = Dispatchers.IO.limitedParallelism(1)
    init { update() }

    // Серіалізуємо файлові операції поза головним потоком.
    fun update(csv: Boolean = false, message: String = "", action: Archive.() -> Unit = {}) {
        viewModelScope.launch(worker) {
            try {
                archive.action()
                log.value = Log(archive.read(csv), archive.files(), message)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                log.update { it.copy(info = "Перевірте формат, наявність і розмір файлу (до 20 МБ)") }
            }
        }
    }

    // CPU процесу за інтервал нормовано на кількість доступних ядер.
    val resources = flow {
        val manager = app.getSystemService(ActivityManager::class.java)
        val battery = app.getSystemService(BatteryManager::class.java)
        var last = SystemClock.elapsedRealtime()
        var cpu = android.os.Process.getElapsedCpuTime()
        while (true) {
            val memory = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
            val now = SystemClock.elapsedRealtime()
            val current = android.os.Process.getElapsedCpuTime()
            val load = (current - cpu).toFloat() / maxOf(1L, now - last) / Runtime.getRuntime().availableProcessors()
            emit(Resources(load.coerceIn(0f,1f), 1f-memory.availMem.toFloat()/memory.totalMem,
                battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)))
            cpu = current
            last = now
            delay(1500)
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(), Resources())
}

@Composable
fun Screen(model: StationModel = viewModel()) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var dark by rememberSaveable { mutableStateOf(false) }
    val log by model.log.collectAsStateWithLifecycle()
    Station("Блок GT-07", dark) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Журнал", "Файли", "Ресурси").forEachIndexed { i, name ->
                FilterChip(tab == i, { tab = i }, label = { Text(name) })
            }
        }
        Page {
            when (tab) {
                0 -> JournalTab(log, model)
                1 -> Documents(log, model)
                else -> {
                    val r by model.resources.collectAsStateWithLifecycle()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Темна тема", Modifier.weight(1f))
                        Switch(dark, { dark = it })
                    }
                    Gauge("CPU застосунку", r.cpu, "Частка часу процесу на всіх ядрах")
                    Gauge("Оперативна пам’ять", r.ram, "Зайнята пам’ять пристрою")
                    if (r.battery in 0..100) Gauge("Заряд батареї", r.battery/100f, "Поточна місткість акумулятора")
                    else Text("Батарея недоступна")
                    Text("Оновлення кожні 1,5 с. Натисніть на шкалу для пояснення.")
                }
            }
            if (tab != 2 && log.info.isNotEmpty()) Text(log.info)
        }
    }
}

// Анімація згладжує перехід між послідовними відліками.
@Composable
fun Gauge(name: String, value: Float, help: String) {
    var show by rememberSaveable { mutableStateOf(false) }
    val progress by animateFloatAsState(value, label = name)
    Card(Modifier.fillMaxWidth().clickable { show = !show }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("$name    %.1f %%".format(progress*100), style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(10.dp),
                color = if (progress > .85f && !name.startsWith("Заряд")) Color(0xffDB723E) else MaterialTheme.colorScheme.primary)
            if (show) Text(help)
        }
    }
}

@Composable
private fun JournalTab(log: Log, model: StationModel) {
    var text by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }
    var sorted by rememberSaveable { mutableStateOf(false) }
    Metric("Споживання насосів", "%.2f кВт·год".format(log.rows.sumOf { it.energy }),
        "Годинних інтервалів • ${log.rows.size}")
    Field("За одну годину, кВт·год", text, error = if (error) "Введіть число від 0 до 10 000" else null) {
        text = it
        error = false
    }
    Row {
        Button(onClick = {
            val value = parseEnergy(text)
            error = value == null
            if (value != null) {
                model.update(message = "Збережено у CSV та JSON") { add(value) }
                text = ""
            }
        }) { Text("Додати") }
        TextButton(onClick = { model.update(true, "Прочитано CSV") }) { Text("CSV") }
        TextButton(onClick = { model.update(false, "Прочитано JSON") }) { Text("JSON") }
    }
    FilterChip(sorted, { sorted = !sorted }, label = { Text(if (sorted) "За споживанням ↓" else "За часом ↓") })
    for (row in if (sorted) log.rows.sortedByDescending { it.energy } else log.rows.reversed()) {
        Text("${formatted(row.time)}    •    ${row.energy} кВт·год")
    }
}

@Composable
private fun Documents(log: Log, model: StationModel) {
    val ctx = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.update(message = "Файл додано") { attach(uri) }
    }
    Button(onClick = { pick.launch(arrayOf("image/jpeg","image/png","application/pdf")) }) { Text("Додати фото або PDF") }
    OutlinedButton(enabled = log.rows.isNotEmpty(), onClick = {
        model.update(message = "Звіт сформовано") { report(log.rows) }
    }) { Text("Створити PDF") }
    if (log.rows.isEmpty()) Text("Для звіту додайте показники до журналу.")
    if (failed) Text("На пристрої немає програми для перегляду.")
    for (file in log.files) {
        if (file.extension != "pdf") AsyncImage(file, "Фото об’єкта", Modifier.fillMaxWidth().height(150.dp))
        TextButton(onClick = {
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
            failed = runCatching {
                ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,ctx.contentResolver.getType(uri))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            }.isFailure
        }) { Text(file.name) }
    }
}

