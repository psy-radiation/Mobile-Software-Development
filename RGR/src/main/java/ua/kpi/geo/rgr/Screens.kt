package ua.kpi.geo.rgr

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

import androidx.compose.foundation.lazy.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.text.font.FontWeight

@Composable
fun Overview(data: Dashboard, vm: StationViewModel) = Page {
    val r = data.rows.firstOrNull()
    if (r == null) {
        Panel("Навчальна станція", "Немає даних", "Завантажте приклад або введіть показники на вкладці «Розрахунок».")
    } else {
        Panel("Чиста потужність  /  ${r.id}", "${r.net.display()} кВт",
            if (r.net < data.limit) "Нижче порога" else "Потужність у межах моделі", r.net < data.limit)
        PairLine("Подача", "${r.hot.display()} °C")
        PairLine("Повернення", "${r.cold.display()} °C")
        PairLine("Витрата води", "${r.flow.display()} кг/с")
        PairLine("Насоси", "${r.pump.display()} кВт")
        PairLine("Без підтвердження", "${data.pending} з ${data.alerts.size} подій")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = vm::seed) { Text("Приклад") }
        OutlinedButton(onClick = vm::sync) { Text("Отримати з API") }
    }
    Text("Кожен запис відповідає одній умовній годині. Огляд показує останній доданий запис.",
        style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun Calculator(vm: StationViewModel) = Page {
    var a by rememberSaveable { mutableStateOf("160") }
    var b by rememberSaveable { mutableStateOf("70") }
    var c by rememberSaveable { mutableStateOf("42") }
    var d by rememberSaveable { mutableStateOf("96") }
    val r = Reading("M", parse(a), parse(b), parse(c), parse(d), "Вручну")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Input("Подача, °C", a, Modifier.weight(1f)) { a = it }
        Input("Повернення, °C", b, Modifier.weight(1f)) { b = it }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Input("Витрата, кг/с", c, Modifier.weight(1f)) { c = it }
        Input("Насоси, кВт", d, Modifier.weight(1f)) { d = it }
    }
    if (r.valid()) {
        Panel("Чиста потужність", "${r.net.display()} кВт", "ККД 12 %    /    ΔT = ${(r.hot-r.cold).display()} °C", r.net < 0)
        PairLine("Тепловий потік", "${r.heat.display()} кВт")
        PairLine("Генератор", "${r.gross.display()} кВт")
        if (r.net < 0) Text("Насоси споживають більше, ніж виробляє генератор.", color = rust)
        Button(onClick = { vm.save(r.copy(id = "M${System.currentTimeMillis()}")) }) { Text("Додати годину") }
    } else Text("Перевірте дані. Подача (1–250 °C) має перевищувати повернення (0–150 °C). Витрата 0,1–150 кг/с, насоси 0–500 кВт.", color = rust)
}

@Composable
fun Journal(data: Dashboard, vm: StationViewModel) {
    var low by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Reading?>(null) }
    val rows = if (low) data.alerts else data.rows
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { FilterChip(low, { low = !low }, label = { Text("Лише нижче порога  ·  ${data.alerts.size}") }) }
        if (rows.isEmpty()) item { Text("Немає записів") }
        items(rows, key = { it.id }) { r ->
            Surface(shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("${r.id}    /    ${r.origin}", style = MaterialTheme.typography.labelMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${r.net.display()} кВт", Modifier.weight(1f),
                            color = if (r.net < data.limit) rust else pine,
                            style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = { selected = r }) { Text("Видалити") }
                    }
                    Text("${r.hot.display()} / ${r.cold.display()} °C     ${r.flow.display()} кг/с     ${r.pump.display()} кВт",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    selected?.let { r ->
        AlertDialog(onDismissRequest = { selected = null },
            title = { Text("Видалити ${r.id}?") }, text = { Text("Підсумок буде перераховано.") },
            confirmButton = { TextButton(onClick = { vm.delete(r); selected = null }) { Text("Так, видалити") } },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Скасувати") } })
    }
}

@Composable
fun Analysis(data: Dashboard) = Page {
    val rows = data.rows
    if (rows.isEmpty()) {
        Text("Додайте інтервали для аналізу.")
        return@Page
    }
    Panel("Чистий виробіток", "${data.total.display()} кВт·год", "Кількість годин • ${rows.size}")
    val sample = rows.take(8).reversed()
    Text("Потужність за останні ${sample.size} год, кВт", fontWeight = FontWeight.Bold)
    // Шкала охоплює нуль, поріг та обидві крайні точки.
    Canvas(Modifier.fillMaxWidth().height(138.dp)) {
        val high = maxOf(sample.maxOf { it.net }, data.limit, 1.0)
        val low = minOf(sample.minOf { it.net }, 0.0)
        fun y(v: Double) = (size.height * (high-v)/(high-low)).toFloat()
        val step = size.width / sample.size
        sample.forEachIndexed { i, r ->
            drawRect(if (r.net < data.limit) rust else pine,
                Offset((i+.18f)*step, minOf(y(0.0), y(r.net))),
                Size(.64f*step, kotlin.math.abs(y(0.0)-y(r.net))))
        }
        for (v in listOf(0.0, data.limit))
            drawLine(Color(0xffE4A13D), Offset(0f,y(v)), Offset(size.width,y(v)), 4f)
    }
    Text("Зліва направо від давніших до новіших. Руді стовпчики нижче ${data.limit.display()} кВт.",
        style = MaterialTheme.typography.bodySmall)
    PairLine("Середня за всі години", "${(data.total/rows.size).display()} кВт")
    PairLine("Мінімальна", "${rows.minOf { it.net }.display()} кВт")
    PairLine("Максимальна", "${rows.maxOf { it.net }.display()} кВт")
}

@Composable
fun Alerts(data: Dashboard, vm: StationViewModel) = Page {
    var input by rememberSaveable(data.limit) { mutableStateOf(data.limit.toString()) }
    val value = parse(input)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Input("Поріг, кВт", input, Modifier.weight(1f)) { input = it }
        Button(onClick = { vm.limit(value) }, enabled = value in 0.0..10000.0) { Text("Зберегти") }
    }
    if (value !in 0.0..10000.0) Text("Допустимо 0–10 000 кВт", color = rust)
    Text("Нижче ${data.limit.display()} кВт • ${data.alerts.size}", style = MaterialTheme.typography.titleLarge)
    Text("Підтвердження фіксує перегляд запису. Воно зберігається після зміни порога.")
    for (r in data.alerts) {
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${r.id}   /   ${r.net.display()} кВт", color = rust, fontWeight = FontWeight.Bold)
                Text("Дефіцит ${(data.limit-r.net).display()} кВт")
                if (r.id in data.seen) Text("Переглянуто", color = pine)
                else OutlinedButton(onClick = { vm.mark(r) }) { Text("Підтвердити") }
            }
        }
    }
}
