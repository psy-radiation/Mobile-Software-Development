package ua.kpi.geo.rgr

import androidx.room.*
import java.util.Locale

// Один запис описує один умовний годинний інтервал.
@Entity
data class Reading(
    @PrimaryKey val id: String,
    val hot: Double,
    val cold: Double,
    val flow: Double,
    val pump: Double,
    val origin: String
) {
    val heat get() = 4.18 * flow * (hot - cold)
    val gross get() = heat * 0.12
    val net get() = gross - pump

    fun valid() = id.isNotBlank() && id.length <= 50 &&
        hot in 1.0..250.0 && cold in 0.0..150.0 &&
        hot > cold && flow in 0.1..150.0 && pump in 0.0..500.0
}

@Entity(foreignKeys = [ForeignKey(
    entity = Reading::class, parentColumns = ["id"],
    childColumns = ["readingId"], onDelete = ForeignKey.CASCADE
)])
data class Review(@PrimaryKey val readingId: String, val time: Long)

@Entity
data class Settings(@PrimaryKey val id: Int = 1, val limitKw: Double = 1500.0)

data class Dashboard(
    val rows: List<Reading> = emptyList(),
    val seen: Set<String> = emptySet(),
    val limit: Double = 1500.0
) {
    val alerts get() = rows.filter { it.net < limit }
    val pending get() = alerts.count { it.id !in seen }
    val total get() = rows.sumOf { it.net } // Δt = 1 год
}

fun Double.display() = String.format(Locale.forLanguageTag("uk-UA"), "%.1f", this)
fun parse(value: String) = value.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN

fun example() = listOf(
    Reading("D01", 148.0, 72.0, 39.0, 90.0, "Модель"),
    Reading("D02", 150.0, 70.0, 42.0, 98.0, "Модель"),
    Reading("D03", 155.0, 70.0, 43.0, 97.0, "Модель"),
    Reading("D04", 140.0, 75.0, 37.0, 96.0, "Модель"),
    Reading("D05", 152.0, 70.0, 41.0, 94.0, "Модель"),
    Reading("D06", 160.0, 70.0, 42.0, 96.0, "Модель")
)
