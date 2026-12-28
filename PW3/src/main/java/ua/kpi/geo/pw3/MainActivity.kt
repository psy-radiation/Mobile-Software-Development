package ua.kpi.geo.pw3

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
import android.net.ConnectivityManager
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.IOException

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Screen() }
    }
}

data class State(val token: String = "", val rows: List<Reading> = emptyList(),
    val busy: Boolean = false, val error: String? = null)

class NetworkModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository()
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val mutable = MutableStateFlow(State())
    val ui = mutable.asStateFlow()
    fun logout() { mutable.value = State() }
    fun dismiss() { mutable.update { it.copy(error = null) } }

    // Повторюємо лише читання, щоб не створити дублікат запису.
    fun request(name: String? = null, password: String = "", item: Reading? = null, remove: Boolean = false) {
        if (ui.value.busy) return
        mutable.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                if (connectivity.activeNetwork == null) {
                    mutable.update { it.copy(error = "Немає підключення до мережі") }
                    Log.w("Geo", "Мережа недоступна")
                    return@launch
                }
                val token = if (name != null) repo.login(name, password) else ui.value.token
                require(token.isNotBlank())
                val rows = try { repo.readings(token, item, remove) }
                catch (e: IOException) {
                    if (item != null) throw e
                    delay(800)
                    repo.readings(token, null, false)
                }
                mutable.value = State(token, rows)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("Geo", "Помилка запиту", e)
                val message = when (e) {
                    is HttpException -> when (e.code()) {
                        401 -> { logout(); "Неправильний логін або пароль. Увійдіть знову." }
                        403 -> "Недостатньо прав"
                        404 -> "Запис не знайдено. Оновіть список."
                        400 -> "Помилка у введених даних"
                        else -> "Помилка HTTP ${e.code()}"
                    }
                    is IOException -> "Перевірте мережу й локальний сервер"
                    else -> "Некоректні дані сервера"
                }
                mutable.update { it.copy(error = message) }
            } finally { mutable.update { it.copy(busy = false) } }
        }
    }
}

@Composable
fun Screen(model: NetworkModel = viewModel()) {
    val state by model.ui.collectAsStateWithLifecycle()
    Station("Сервер станції") {
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Page {
            if (state.token.isBlank()) {
                Login(true) { name, pass -> model.request(name, pass) }
                Text("Перегляд без редагування • guest / geo123")
            } else {
                val edit = state.token.startsWith("operator.")
                Text(if (edit) "Оператор • читання та запис" else "Гість • лише читання")
                Row {
                    Button(onClick = { model.request() }, enabled = !state.busy) { Text("Оновити") }
                    TextButton(onClick = model::logout, enabled = !state.busy) { Text("Вийти") }
                }
                Editor(state.rows, { model.request(item = it) }, { model.request(item = it, remove = true) }, edit && !state.busy)
            }
        }
        state.error?.let {
            AlertDialog(onDismissRequest = model::dismiss, text = { Text(it) },
                confirmButton = { TextButton(onClick = model::dismiss) { Text("Закрити") } })
        }
    }
}
