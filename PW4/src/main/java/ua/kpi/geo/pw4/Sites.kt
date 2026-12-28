package ua.kpi.geo.pw4

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random

data class Site(val name: String, val type: String, val kw: Int, val lat: Double, val lon: Double,
    val updated: LocalDateTime = LocalDateTime.now()) {
    val time get() = updated.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"))
}

private val sites = listOf(
    Site("Берегове", "Блок", 1896, 48.20, 22.64),
    Site("Косонь", "Насос", 105, 48.26, 22.46),
    Site("Мукачево", "Блок", 1430, 48.44, 22.72),
    Site("Виноградів", "Насос", 86, 48.14, 23.03),
    Site("Хуст", "Блок", 1210, 48.18, 23.30)
)

class SiteModel : ViewModel() {
    val query = MutableStateFlow("")
    val type = MutableStateFlow("Усі")
    val byDate = MutableStateFlow(false)
    val error = MutableStateFlow("")
    // Холодний потік оновлює по одному об’єкту кожні три секунди.
    private val readings = flow {
        val current = sites.toMutableList()
        var index = 0
        while (true) {
            emit(current.toList())
            delay(3000)
            val s = sites[index]
            current[index] = s.copy(kw = (sites[index].kw + Random.nextInt(-15,16)), updated = LocalDateTime.now())
            index = (index + 1) % sites.size
        }
    }.map { list -> list.filter { it.kw >= 0 } }
        .catch { error.value = "Потік перервано. Показано початкові значення."; emit(sites) }

    // Фільтри не перезапускають генератор вимірювань.
    val visible = combine(readings, query, type, byDate) { list, text, kind, date ->
        val matches = list.filter { it.name.contains(text.trim(), true) && (kind == "Усі" || kind == it.type) }
        if (date) matches.sortedByDescending { it.updated } else matches.sortedByDescending { it.kw }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), sites)
}
