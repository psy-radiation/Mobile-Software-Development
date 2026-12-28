package ua.kpi.geo.rgr

import androidx.lifecycle.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.IOException
import retrofit2.HttpException

class StationViewModel(private val repo: Repository) : ViewModel() {
    val state = repo.dashboard.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), Dashboard()
    )
    private val notice = MutableStateFlow("")
    val message = notice.asStateFlow()
    private val working = MutableStateFlow(false)
    val busy = working.asStateFlow()

    private fun perform(action: suspend () -> String) {
        if (working.value) return
        working.value = true
        notice.value = ""
        viewModelScope.launch {
            try {
                notice.value = action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice.value = when (e) {
                    is IOException -> "Сервер недоступний. Локальні дані збережено."
                    is HttpException -> "Помилка HTTP ${e.code()}"
                    is IllegalArgumentException -> "Перевірте вхідні дані"
                    else -> "Не вдалося виконати операцію"
                }
            } finally { working.value = false }
        }
    }

    fun seed() = perform { "Додано інтервалів • ${repo.add(example())}" }
    fun sync() = perform { "Отримано нових інтервалів • ${repo.sync()}" }
    fun save(r: Reading) = perform {
        if (repo.add(listOf(r)) == 1) "Запис додано" else "Інтервал уже існує"
    }
    fun delete(r: Reading) = perform { repo.delete(r); "Запис видалено" }
    fun mark(r: Reading) = perform { repo.acknowledge(r); "Перегляд підтверджено" }
    fun limit(value: Double) = perform { repo.threshold(value); "Поріг збережено" }
    fun clearMessage() { notice.value = "" }
}
