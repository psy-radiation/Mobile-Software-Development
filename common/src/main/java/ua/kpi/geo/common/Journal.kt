package ua.kpi.geo.common

import android.app.Application
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity
data class Reading(@PrimaryKey(autoGenerate = true) val id: Int = 0, val well: String, val temp: Double)

@Dao
interface ReadingDao {
    @Query("SELECT * FROM Reading ORDER BY id DESC")
    fun observe(): Flow<List<Reading>>
    @Upsert suspend fun save(item: Reading)
    @Delete suspend fun delete(item: Reading)
}

@Database(entities = [Reading::class], version = 1, exportSchema = false)
abstract class Journal : RoomDatabase() {
    abstract fun readings(): ReadingDao
}

class LocalRepository(app: Application) {
    private val db = Room.databaseBuilder(app, Journal::class.java, "station.db").build()
    private val dao = db.readings()
    // Room повторює запит після кожної зміни таблиці.
    val data = dao.observe()
    suspend fun save(item: Reading) = dao.save(item)
    suspend fun delete(item: Reading) = dao.delete(item)
    fun close() = db.close()
}

fun valid(item: Reading) = item.well.isNotBlank() && item.well.length <= 40 && item.temp in 0.0..300.0
