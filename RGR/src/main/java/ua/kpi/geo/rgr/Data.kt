package ua.kpi.geo.rgr

import androidx.room.*
import kotlinx.coroutines.flow.*
import retrofit2.http.GET

@Dao
interface StationDao {
    @Query("SELECT * FROM Reading ORDER BY rowid DESC")
    fun readings(): Flow<List<Reading>>

    @Query("SELECT * FROM Review")
    fun reviews(): Flow<List<Review>>

    @Query("SELECT * FROM Settings WHERE id = 1")
    fun settings(): Flow<Settings?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(rows: List<Reading>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun mark(review: Review)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setLimit(settings: Settings)

    @Delete suspend fun remove(row: Reading)
}

@Database(entities = [Reading::class, Review::class, Settings::class],
    version = 1, exportSchema = false)
abstract class StationDb : RoomDatabase() {
    abstract fun dao(): StationDao
}

// Відсутній ключ JSON не повинен перетворитися на нульове показання.
data class HourDto(
    val id: String?, val hot: Double?, val cold: Double?,
    val flow: Double?, val pump: Double?
) {
    fun toReading() = Reading(requireNotNull(id), requireNotNull(hot),
        requireNotNull(cold), requireNotNull(flow), requireNotNull(pump), "REST")
}

interface Telemetry {
    @GET("hours") suspend fun hours(): List<HourDto>
}

class Repository(private val dao: StationDao, private val api: Telemetry) {
    // Усі екрани бачать однакову вибірку, зокрема без мережі.
    val dashboard = combine(dao.readings(), dao.reviews(), dao.settings()) { rows, reviews, s ->
        Dashboard(rows, reviews.map { it.readingId }.toSet(), s?.limitKw ?: 1500.0)
    }

    suspend fun add(rows: List<Reading>): Int {
        require(rows.isNotEmpty() && rows.all { it.valid() })
        return dao.insert(rows).count { it != -1L }
    }

    suspend fun sync(): Int {
        val batch = api.hours().map { it.toReading() }
        require(batch.all { it.id.matches(Regex("S[0-9]{2,10}")) })
        return add(batch)
    }

    suspend fun threshold(kw: Double) {
        require(kw in 0.0..10000.0)
        dao.setLimit(Settings(limitKw = kw))
    }

    suspend fun acknowledge(r: Reading) = dao.mark(Review(r.id, System.currentTimeMillis()))
    suspend fun delete(r: Reading) = dao.remove(r)
}
