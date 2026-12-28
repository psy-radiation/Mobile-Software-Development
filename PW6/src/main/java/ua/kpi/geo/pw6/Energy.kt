package ua.kpi.geo.pw6

data class Sample(val time: Long, val energy: Double)

// Межі навчальної моделі для одного годинного інтервалу.
fun parseEnergy(raw: String): Double? =
    raw.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..10000.0 }

fun csv(data: List<Sample>) = "time_ms,kWh\n" + data.joinToString("\n") { "${it.time},${it.energy}" }

fun parseCsv(text: String): List<Sample> {
    val lines = text.trim().lines()
    require(lines.first() == "time_ms,kWh")
    return lines.drop(1).map {
        val parts = it.split(',')
        require(parts.size == 2)
        Sample(parts[0].toLong().also { t -> require(t >= 0) }, requireNotNull(parseEnergy(parts[1])))
    }
}
