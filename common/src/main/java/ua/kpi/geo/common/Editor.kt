package ua.kpi.geo.common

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


@Composable
fun Editor(rows: List<Reading>, save: (Reading) -> Unit, delete: (Reading) -> Unit, writable: Boolean = true) {
    var id by rememberSaveable { mutableIntStateOf(0) }
    var well by rememberSaveable { mutableStateOf("") }
    var temp by rememberSaveable { mutableStateOf("") }
    var check by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(false) }
    fun edit(r: Reading?) {
        id = r?.id ?: 0
        well = r?.well.orEmpty()
        temp = r?.temp?.toString().orEmpty()
        check = false
    }
    if (writable) {
        val item = Reading(id, well.trim(), number(temp))
        Field("Назва свердловини", well, error = if (check && item.well.length !in 1..40) "Введіть від 1 до 40 символів" else null) { well = it }
        Field("Температура, °C", temp, error = if (check && item.temp !in 0.0..300.0) "Допустимо від 0 до 300 °C" else null) { temp = it }
        Row {
            Button(onClick = {
                check = true
                if (valid(item)) { save(item); edit(null) }
            }) { Text(if (id == 0) "Додати запис" else "Зберегти зміни") }
            if (id != 0) TextButton(onClick = { edit(null) }) { Text("Скасувати") }
        }
    }
    Field("Пошук за назвою", query) { query = it }
    FilterChip(sort, { sort = !sort }, label = { Text("Спочатку найгарячіші") })
    val matches = rows.filter { it.well.contains(query.trim(), true) }
    if (matches.isEmpty()) Text("Записів немає")
    for (r in if (sort) matches.sortedByDescending { it.temp } else matches) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text("${r.well}   •   ${r.temp} °C", style = MaterialTheme.typography.titleMedium)
                if (writable) Row {
                    TextButton(onClick = { edit(r) }) { Text("Змінити") }
                    TextButton(onClick = { if (id == r.id) edit(null); delete(r) }) { Text("Видалити") }
                }
            }
        }
    }
}
