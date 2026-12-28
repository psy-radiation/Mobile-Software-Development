package ua.kpi.geo.pw1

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
import androidx.compose.ui.geometry.Offset
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Screen() }
    }
}

@Composable
fun Screen() {
    var auth by rememberSaveable { mutableStateOf(false) }
    var hot by rememberSaveable { mutableStateOf("160") }
    var cold by rememberSaveable { mutableStateOf("70") }
    var flow by rememberSaveable { mutableStateOf("42") }
    Station(if (auth) "Кабінет оператора" else "Потужність станції") {
        Page {
            if (auth) {
                Login { _, _ -> auth = false }
                OutlinedButton(onClick = { auth = false }) { Text("До розрахунку") }
            } else {
                val result = power(number(hot), number(cold), number(flow))
                Metric("Електрична потужність", result?.let { "%.1f кВт".format(it) } ?: "Немає даних",
                    "Блок 01    •    ККД 12 %    •    Водяний контур")
                LoopDiagram()
                Field("Подача, °C", hot) { hot = it }
                Field("Повернення, °C", cold) { cold = it }
                Field("Масова витрата, кг/с", flow) { flow = it }
                if (result == null) Text("Подача має бути гарячішою за повернення. Перевірте температури й витрату.",
                    color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = {
                        hot = Random.nextInt(130, 191).toString()
                        flow = Random.nextInt(25, 61).toString()
                        cold = "70"
                    }) { Text("Оновити дані") }
                    OutlinedButton(onClick = { auth = true }) { Text("Вхід") }
                }
                Text("Демонстраційні дані. Результат змінюється під час введення.")
            }
        }
    }
}

// Схема подачі та повторного закачування води.
@Composable
private fun LoopDiagram() {
    Canvas(Modifier.fillMaxWidth().height(62.dp)) {
        val w = size.width
        val h = size.height
        val red = Color(0xffBF542B)
        drawLine(Color(0xffA9C8B9), Offset(0f,h*.56f), Offset(w,h*.56f), 4f)
        for (i in 1..3) {
            val y = h * (.65f + i * .1f)
            drawLine(Color(0xffD5DED7), Offset(0f,y), Offset(w,y), 4f)
        }
        for ((x, c) in listOf(.22f to red, .78f to pine)) {
            drawLine(c, Offset(w*x,h), Offset(w*x,h*.28f), 10f)
            drawLine(c, Offset(w*x,h*.28f), Offset(w*.5f,h*.28f), 10f)
        }
        drawCircle(pine, h*.27f, Offset(w*.5f,h*.28f))
        drawCircle(mint, h*.12f, Offset(w*.5f,h*.28f))
    }
}
