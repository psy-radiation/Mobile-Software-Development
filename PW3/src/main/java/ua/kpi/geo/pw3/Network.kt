package ua.kpi.geo.pw3

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import ua.kpi.geo.common.*

data class Credentials(val login: String, val password: String)
data class Session(val token: String)

interface Service {
    @POST("login") suspend fun login(@Body user: Credentials): Session
    @GET("readings") suspend fun list(@Header("Authorization") auth: String): List<Reading>
    @POST("readings") suspend fun save(@Header("Authorization") auth: String, @Body r: Reading): List<Reading>
    @HTTP(method = "DELETE", path = "readings", hasBody = true)
    suspend fun delete(@Header("Authorization") auth: String, @Body r: Reading): List<Reading>
}

// Порт пристрою переспрямовано на тестовий сервер через adb reverse.
class Repository {
    private val api = Retrofit.Builder().baseUrl("http://127.0.0.1:8765/")
        .addConverterFactory(GsonConverterFactory.create()).build().create(Service::class.java)
    suspend fun login(name: String, password: String) = api.login(Credentials(name, password)).token
    suspend fun readings(token: String, item: Reading?, remove: Boolean): List<Reading> {
        val auth = "Bearer $token"
        val result = when {
            item == null -> api.list(auth)
            remove -> api.delete(auth, item)
            else -> api.save(auth, item)
        }
        require(result.all { it.id > 0 && valid(it) })
        return result
    }
}
