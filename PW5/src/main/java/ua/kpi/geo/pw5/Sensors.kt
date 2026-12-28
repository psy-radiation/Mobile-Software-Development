package ua.kpi.geo.pw5

import android.app.*
import android.content.Context
import android.hardware.*
import androidx.lifecycle.*
import androidx.work.Worker
import androidx.work.WorkerParameters
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlin.random.Random

data class SensorData(val x: Float? = null, val y: Float = 0f, val light: Float? = null)

class SensorModel(app: Application) : AndroidViewModel(app) {
    private val manager = app.getSystemService(SensorManager::class.java)
    // callbackFlow прив’язує слухача до активної підписки на екран.
    val reading = callbackFlow {
        var state = SensorData()
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            override fun onSensorChanged(event: SensorEvent) {
                val v = event.values
                if (!v.all { it.isFinite() }) return
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> if (v.size >= 2) state = state.copy(x = v[0], y = v[1])
                    Sensor.TYPE_LIGHT -> if (v[0] >= 0) state = state.copy(light = v[0])
                }
                trySend(state)
            }
        }
        for (type in listOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_LIGHT)) {
            manager.getDefaultSensor(type)?.let { manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }
        awaitClose { manager.unregisterListener(listener) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), SensorData())

    // За кожні три секунди додаємо одну умовну годину моделі.
    val history = flow {
        var list = listOf(38,45,48,52,42,41,53,46,61,50,39,57)
        while (true) {
            emit(list)
            delay(3000)
            list = list.drop(1) + Random.nextInt(34,65)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

class Reminder(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return Result.success()
        manager.createNotificationChannel(NotificationChannel("sensor", "Огляд датчиків", NotificationManager.IMPORTANCE_DEFAULT))
        val note = Notification.Builder(applicationContext, "sensor")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("ГеоТепло • контрольний огляд")
            .setContentText(inputData.getString("summary")).build()
        manager.notify(7, note)
        return Result.success()
    }
}
