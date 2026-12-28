package ua.kpi.geo.pw2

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
import android.app.Application
import androidx.navigation.compose.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Screen() }
    }
}

class LogModel(app: Application) : AndroidViewModel(app) {
    private val repo = LocalRepository(app)
    val rows = repo.data.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun save(r: Reading) { if (valid(r)) viewModelScope.launch { repo.save(r) } }
    fun remove(r: Reading) { viewModelScope.launch { repo.delete(r) } }
    override fun onCleared() = repo.close()
}

@Composable
fun Screen(model: LogModel = viewModel()) {
    val nav = rememberNavController()
    val data by model.rows.collectAsStateWithLifecycle()
    // Один екземпляр ViewModel обслуговує меню, введення й огляд.
    NavHost(nav, startDestination = "menu") {
        composable("menu") {
            Station("Головне меню") {
                Page {
                    Metric("Журнал температур", "${data.size} записів", "Локальне сховище Room")
                    for ((route, label) in listOf("log" to "Журнал свердловин", "stats" to "Зведення", "login" to "Профіль оператора")) {
                        Button(onClick = { nav.navigate(route) }, Modifier.fillMaxWidth()) { Text(label) }
                    }
                }
            }
        }
        composable("log") {
            Station("Журнал свердловин") {
                TextButton(onClick = { nav.popBackStack() }) { Text("‹ Головне меню") }
                Page { Editor(data, model::save, model::remove) }
            }
        }
        composable("stats") {
            Station("Зведення") {
                if (data.isEmpty()) Text("Спочатку додайте показники до журналу.")
                else Metric("Середня температура", "%.1f °C".format(data.map { it.temp }.average()),
                    "Максимум ${data.maxOf { it.temp }} °C")
                Button(onClick = { nav.popBackStack() }) { Text("До меню") }
            }
        }
        composable("login") {
            Station("Профіль оператора") {
                Page { Login { _, _ -> nav.popBackStack(); nav.navigate("log") } }
            }
        }
    }
}
