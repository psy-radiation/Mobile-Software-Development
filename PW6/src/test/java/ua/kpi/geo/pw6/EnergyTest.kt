package ua.kpi.geo.pw6

import org.junit.Assert.*
import org.junit.Test

class EnergyTest {
    // Допускаємо обидва десяткові роздільники та обидві межі.
    @Test fun boundaries() {
        assertEquals(0.0, parseEnergy("0"))
        assertEquals(10000.0, parseEnergy("10000"))
        assertEquals(45.25, parseEnergy(" 45,25 "))
    }
    @Test fun invalid() {
        listOf("", "-1", "NaN", "Infinity", "10000.1", "abc").forEach { assertNull(parseEnergy(it)) }
    }
    @Test fun roundTrip() {
        val rows = listOf(Sample(7, 55.1), Sample(8, 0.0))
        assertEquals(rows, parseCsv(csv(rows)))
        assertTrue(parseCsv(csv(emptyList())).isEmpty())
    }
    // Пошкоджений рядок не повинен непомітно зникати з підсумку.
    @Test(expected = IllegalArgumentException::class)
    fun brokenRow() { parseCsv("time_ms,kWh\n9,-2") }
}
