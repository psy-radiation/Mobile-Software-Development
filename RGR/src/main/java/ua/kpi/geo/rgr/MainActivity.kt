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

import androidx.navigation.compose.*
import androidx.room.Room
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType

class StationApp : android.app.Application() {
    val db by lazy { Room.databaseBuilder(this, StationDb::class.java, "station.db").build() }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val factory = viewModelFactory {
            initializer {
                val db = (application as StationApp).db
                val api = Retrofit.Builder().baseUrl("http://127.0.0.1:8777/")
                    .addConverterFactory(GsonConverterFactory.create())
                    .build().create(Telemetry::class.java)
                StationViewModel(Repository(db.dao(), api))
            }
        }
        setContent { Station(viewModel(factory = factory)) }
    }
}

val pine = Color(0xff00594D)
val rust = Color(0xffA63B17)
val paper = Color(0xffF4F7F5)

@Composable
fun Station(vm: StationViewModel) {
    val nav = rememberNavController()
    val routes = listOf("Огляд", "Розрахунок", "Журнал", "Аналіз", "Події")
    val titles = listOf("Стан блока", "Баланс потужності", "Журнал вимірювань",
        "Виробіток енергії", "Контроль відхилень")
    val entry by nav.currentBackStackEntryAsState()
    val page = entry?.destination?.route?.toIntOrNull() ?: 0
    val data by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    MaterialTheme(colorScheme = lightColorScheme(primary = pine, background = paper,
        surface = Color.White, secondaryContainer = Color(0xffD9F2E7))) {
        Scaffold(bottomBar = {
            Surface(shadowElevation = 4.dp) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly) {
                    routes.forEachIndexed { i, label ->
                        val color = if (page == i) pine else Color.DarkGray
                        Column(Modifier.clickable {
                            vm.clearMessage()
                            nav.navigate("$i") {
                                popUpTo("0") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("0${i+1}", color = color, fontWeight = FontWeight.Bold)
                            Text(label, style = MaterialTheme.typography.labelMedium, color = color)
                            Spacer(Modifier.height(5.dp))
                            Box(Modifier.height(3.dp).width(28.dp)
                                .background(if (page == i) pine else Color.Transparent))
                        }
                    }
                }
            }
        }) { insets ->
            Column(Modifier.padding(insets).padding(horizontal = 16.dp).imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Spacer(Modifier.height(6.dp))
                Text("ГЕОТЕПЛО     /     GT-07     /     СИМУЛЯЦІЯ",
                    style = MaterialTheme.typography.labelMedium, color = pine, fontWeight = FontWeight.Bold)
                Text(titles[page], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (message.isNotBlank()) Text(message, Modifier.clickable { vm.clearMessage() }, color = pine)
                NavHost(nav, startDestination = "0", modifier = Modifier.weight(1f)) {
                    composable("0") { Overview(data, vm) }
                    composable("1") { Calculator(vm) }
                    composable("2") { Journal(data, vm) }
                    composable("3") { Analysis(data) }
                    composable("4") { Alerts(data, vm) }
                }
            }
        }
    }
}

@Composable
fun Panel(label: String, value: String, note: String, warning: Boolean = false) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = if (warning) rust else pine, contentColor = Color.White) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label)
            Text(value, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(note, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun Input(label: String, text: String, modifier: Modifier = Modifier, edit: (String) -> Unit) {
    OutlinedTextField(text, edit, modifier, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
fun PairLine(name: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(name)
        Text(value, fontWeight = FontWeight.Bold)
    }
    HorizontalDivider()
}
