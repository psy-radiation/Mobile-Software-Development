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

import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.font.FontWeight

val pine = Color(0xff075B50)
val mint = Color(0xffB9F5DA)

@Composable
fun Station(title: String, dark: Boolean = false, body: @Composable ColumnScope.() -> Unit) {
    MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = mint)
        else lightColorScheme(primary = pine, background = Color(0xffF3F6F4),
            surface = Color.White, surfaceVariant = Color(0xffDCEDE6))) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Spacer(Modifier.height(6.dp))
                Text("ГЕОТЕПЛО    /    ГЕОТЕРМАЛЬНА ЕС", color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                body()
            }
        }
    }
}

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
fun Metric(label: String, value: String, note: String) {
    Surface(shape = MaterialTheme.shapes.large, color = pine, contentColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, color = mint)
            Text(value, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(note, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun Field(label: String, value: String, secret: Boolean = false, error: String? = null, change: (String) -> Unit) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        isError = error != null, supportingText = if (error == null) null else ({ Text(error) }))
}

fun invalidAccount(login: String, password: String, repeat: String?) = when {
    login.trim().length < 3 -> "Логін має містити щонайменше 3 символи"
    password.isBlank() || password.length < 6 -> "Введіть щонайменше 6 символів пароля"
    repeat != null && repeat != password -> "Паролі не збігаються"
    else -> null
}

// Навчальний обліковий запис існує лише в пам’яті екрана.
@Composable
fun Login(remote: Boolean = false, submit: (String, String) -> Unit) {
    var register by rememberSaveable { mutableStateOf(false) }
    var login by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var account by remember { mutableStateOf("operator" to "geo123") }
    var hint by remember { mutableStateOf("") }
    Text(if (register) "Реєстрація" else "Вхід до системи", style = MaterialTheme.typography.titleLarge)
    Field("Логін", login) { login = it }
    Field("Пароль", pass, true) { pass = it }
    if (register) Field("Повторіть пароль", repeat, true) { repeat = it }
    if (hint.isNotEmpty()) Text(hint)
    Button(onClick = {
        val error = invalidAccount(login, pass, repeat.takeIf { register })
        when {
            error != null -> hint = error
            register -> {
                account = login.trim() to pass
                register = false
                pass = ""
                repeat = ""
                hint = "Профіль створено. Введіть пароль для входу."
            }
            remote || (login.trim() to pass) == account -> submit(login.trim(), pass)
            else -> hint = "Перевірте логін і пароль"
        }
    }, modifier = Modifier.fillMaxWidth()) { Text(if (register) "Створити профіль" else "Увійти") }
    if (!remote) TextButton(onClick = { register = !register; hint = ""; pass = ""; repeat = "" }) {
        Text(if (register) "До входу" else "Зареєструватися")
    }
    if (remote || account.first == "operator" && account.second == "geo123") Text("Демо • operator / geo123")
}

fun number(input: String) = input.trim().replace(",", ".").toDoubleOrNull() ?: Double.NaN
