package ua.kpi.geo.rgr

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class StationDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun navigation() {
        for (pair in listOf("Розрахунок" to "Баланс потужності", "Журнал" to "Журнал вимірювань",
            "Аналіз" to "Виробіток енергії", "Події" to "Контроль відхилень", "Огляд" to "Стан блока")) {
            ui.onNodeWithText(pair.first).performClick()
            ui.onNodeWithText(pair.second).assertIsDisplayed()
        }
    }

    @Test fun badTemperature() {
        ui.onNodeWithText("Розрахунок").performClick()
        ui.onNodeWithText("1800,0 кВт").assertExists()
        ui.onNodeWithText("160").performTextReplacement("60")
        ui.onNodeWithText("Перевірте дані", substring = true).assertExists()
        ui.onNodeWithText("Додати годину").assertDoesNotExist()
    }

    @Test fun roomIntegration() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ui.activity, StationDb::class.java).build()
        try {
            val repo = Repository(db.dao(), object : Telemetry {
                override suspend fun hours() = emptyList<HourDto>()
            })
            assertEquals(6, repo.add(example()))
            assertEquals(0, repo.add(example()))
            assertEquals("D06", repo.dashboard.first().rows.first().id)
            val r = example().first()
            repo.acknowledge(r)
            assertEquals(1, repo.dashboard.first().pending)
            repo.delete(r)
            assertTrue(db.dao().reviews().first().isEmpty())
            repo.threshold(1700.0)
            assertEquals(1700.0, repo.dashboard.first().limit, 0.0)
        } finally { db.close() }
    }
}
