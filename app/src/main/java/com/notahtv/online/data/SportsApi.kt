package com.notahtv.online.data

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class SportEvent(
    @SerializedName("strEvent") val eventName: String? = null,
    @SerializedName("strLeague") val league: String? = null,
    @SerializedName("strTime") val time: String? = null,
    @SerializedName("intHomeScore") val homeScore: String? = null,
    @SerializedName("intAwayScore") val awayScore: String? = null,
    @SerializedName("strStatus") val status: String? = null
)

data class SportsDayResponse(
    @SerializedName("events") val events: List<SportEvent>? = null
)

object SportsApi {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    suspend fun getTodayMatches(): List<SportEvent> = withContext(Dispatchers.IO) {
        try {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val url = "https://www.thesportsdb.com/api/v1/json/3/eventsday.php?d=$today&s=Soccer"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val body = resp.body?.string().orEmpty()
                gson.fromJson(body, SportsDayResponse::class.java)?.events ?: emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
