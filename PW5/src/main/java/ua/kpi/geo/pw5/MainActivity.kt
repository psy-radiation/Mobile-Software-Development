package ua.kpi.geo.pw5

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
import android.app.NotificationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.geometry.*
import androidx.compose.ui.platform.LocalContext
import androidx.work.*
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Screen() }
    }
}

@Composable
fun Screen(model: SensorModel = viewModel()) {
    val data by model.reading.collectAsStateWithLifecycle()
    val list by model.history.collectAsStateWithLifecycle()
    var orange by rememberSaveable { mutableStateOf(false) }
    val accent = if (orange) Color(0xffB45521) else pine
    Station("Огляд обладнання") {
        Page {
            val light = data.light?.let { "%.0f лк".format(it) } ?: "Немає даних"
            Metric("Освітленість біля пристрою", light,
                data.x?.let { "Прискорення   X %.2f   Y %.2f м/с²".format(it, data.y) } ?: "Акселерометр недоступний")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tilt(data, accent)
                Column(Modifier.padding(start = 16.dp)) {
                    Text("Нахил пристрою", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { orange = !orange }) { Text("Змінити колір") }
                }
            }
            Text("Насоси • кВт·год за годину", style = MaterialTheme.typography.titleLarge)
            Text("Модель • натисніть на графік для деталей")
            if (list.isNotEmpty()) Chart(list, accent)
            Alerts("Під час огляду • $light, " + if (data.x != null) "акселерометр активний" else "немає прискорення")
        }
    }
}

@Composable
private fun Tilt(data: SensorData, color: Color) {
    // Обмеження радіуса утримує маркер усередині шкали.
    val x by animateFloatAsState(-(data.x ?: 0f) / 9.81f, label = "X")
    val y by animateFloatAsState(data.y / 9.81f, label = "Y")
    Canvas(Modifier.size(96.dp)) {
        val r = size.width / 2
        drawCircle(color.copy(alpha = .12f))
        drawLine(color, Offset(0f,r), Offset(2*r,r))
        drawLine(color, Offset(r,0f), Offset(r,2*r))
        val scale = .84f * r / maxOf(1f, kotlin.math.hypot(x,y))
        drawCircle(color, r*.16f, center + Offset(x,y)*scale)
    }
}

@Composable
private fun Chart(history: List<Int>, color: Color) {
    var bars by rememberSaveable { mutableStateOf(false) }
    var zoom by rememberSaveable { mutableStateOf(false) }
    val points = history.takeLast(if (zoom) 6 else 12)
    var selected by remember(points.size) { mutableIntStateOf(points.lastIndex) }
    // Поділ ширини на кількість інтервалів дає індекс під пальцем.
    Canvas(Modifier.fillMaxWidth().height(130.dp).pointerInput(points.size) {
        detectTapGestures { selected = (it.x * points.size / size.width).toInt().coerceIn(points.indices) }
    }) {
        val step = size.width / points.size
        for (i in 0..4) drawLine(Color.LightGray, Offset(0f,size.height*i/4), Offset(size.width,size.height*i/4))
        fun point(i: Int) = Offset((i+.5f)*step, size.height*(1-points[i]/80f))
        for (i in points.indices) {
            val p = point(i)
            val c = if (i == selected) Color(0xffDA652B) else color
            if (bars) drawRect(c, p - Offset(.3f*step,0f), Size(.6f*step,size.height-p.y))
            else {
                if (i > 0) drawLine(color, point(i-1), p, 5f)
                drawCircle(c, if (selected == i) 12f else 7f, p)
            }
        }
    }
    Text("Інтервал ${selected+1} із ${points.size}    •    ${points[selected]} кВт·год")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FilterChip(bars, { bars = !bars }, label = { Text("Стовпчики") })
        FilterChip(zoom, { zoom = !zoom }, label = { Text("Масштаб ×2") })
    }
}

@Composable
private fun Alerts(summary: String) {
    val context = LocalContext.current
    val work = remember { WorkManager.getInstance(context) }
    var status by rememberSaveable { mutableStateOf("") }
    fun schedule() {
        val task = OneTimeWorkRequestBuilder<Reminder>().setInitialDelay(10, TimeUnit.SECONDS)
            .setInputData(workDataOf("summary" to summary)).build()
        work.enqueueUniqueWork("review", ExistingWorkPolicy.REPLACE, task)
        status = "Сповіщення заплановано з мінімальною затримкою 10 с"
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) schedule() else status = "Сповіщення заборонено"
    }
    Row {
        Button(onClick = {
            if (context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) schedule()
            else if (Build.VERSION.SDK_INT >= 33) request.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            else status = "Дозвольте сповіщення в налаштуваннях"
        }) { Text("Нагадати за 10 с") }
        TextButton(onClick = {
            work.cancelUniqueWork("review")
            context.getSystemService(NotificationManager::class.java).cancel(7)
            status = "Сповіщення скасовано"
        }) { Text("Скасувати") }
    }
    Text(status)
}
