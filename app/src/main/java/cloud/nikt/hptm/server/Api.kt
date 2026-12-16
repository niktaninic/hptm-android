package cloud.nikt.hptm.server

import cloud.nikt.hptm.i18n.t
import cloud.nikt.hptm.ride.Ride
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ServerError(val code: Int, message: String) : IOException(message)

/** HPTM server client. all the computing happens there - here it's just requests. */
class Api(
    private val server: () -> String,
    private val token: () -> String?,
    val http: OkHttpClient = defaultClient,
) {
    companion object {
        val defaultClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS) // computing a long route
            .build()
        private val JSON_MT = "application/json".toMediaType()
    }

    private fun request(path: String): Request.Builder {
        val b = Request.Builder().url(server().trimEnd('/') + path)
        token()?.let { b.header("Authorization", it) }
        b.header("Accept-Language", cloud.nikt.hptm.i18n.I18n.lang) // server messages in the app's language
        return b
    }

    private suspend fun execute(r: Request): String = withContext(Dispatchers.IO) {
        http.newCall(r).execute().use { resp ->
            val body = resp.body.string()
            if (!resp.isSuccessful) {
                val msg = try {
                    json.parseToJsonElement(body).jsonObject["message"]?.jsonPrimitive?.content
                } catch (_: Exception) { null }
                throw ServerError(resp.code, msg ?: t("serwer odpowiedział {code}", "code" to resp.code))
            }
            body
        }
    }

    private suspend fun get(path: String) = execute(request(path).get().build())
    private suspend fun post(path: String, body: String) =
        execute(request(path).post(body.toRequestBody(JSON_MT)).build())

    @Serializable private data class PairBody(val code: String, val name: String, val model: String)
    @Serializable private data class SearchResults(val results: List<Place> = emptyList())
    @Serializable private data class Page<T>(val items: List<T> = emptyList())

    /** returns (token, device id). */
    suspend fun pair(code: String, name: String, model: String): Pair<String, String> {
        val o = json.parseToJsonElement(post("/api/hptm/pair", json.encodeToString(PairBody.serializer(), PairBody(code, name, model)))).jsonObject
        val token = o["token"]!!.jsonPrimitive.content
        val id = (o["record"] as JsonObject)["id"]!!.jsonPrimitive.content
        return token to id
    }

    suspend fun search(q: String): List<Place> {
        val url = (server().trimEnd('/') + "/api/hptm/search").toHttpUrl().newBuilder().addQueryParameter("q", q).build()
        val r = Request.Builder().url(url).also { b -> token()?.let { b.header("Authorization", it) } }.get().build()
        return json.decodeFromString(SearchResults.serializer(), execute(r)).results
    }

    suspend fun profiles(): Profiles = json.decodeFromString(Profiles.serializer(), get("/api/hptm/profiles"))

    suspend fun compute(r: RideRequest): RideResult =
        json.decodeFromString(RideResult.serializer(), post("/api/hptm/rides", json.encodeToString(RideRequest.serializer(), r)))

    suspend fun ride(id: String): Ride = Ride.fromJson(get("/api/hptm/rides/$id"))

    suspend fun reportState(s: DeviceState) { post("/api/hptm/state", json.encodeToString(DeviceState.serializer(), s)) }

    suspend fun routes(): List<SavedRoute> =
        json.decodeFromString(Page.serializer(SavedRoute.serializer()), get("/api/collections/routes/records?sort=-updated&perPage=200")).items

    suspend fun saveRoute(r: SavedRoute): SavedRoute {
        // PocketBase assigns the id itself - drop the empty field
        val body = json.encodeToJsonElement(SavedRoute.serializer(), r).jsonObject.filterKeys { it != "id" }.let { JsonObject(it).toString() }
        return json.decodeFromString(SavedRoute.serializer(), post("/api/collections/routes/records", body))
    }

    suspend fun presets(): List<Preset> =
        json.decodeFromString(Page.serializer(Preset.serializer()), get("/api/collections/presets/records?sort=name&perPage=200")).items

    suspend fun savePreset(p: Preset): Preset {
        val body = json.encodeToJsonElement(Preset.serializer(), p).jsonObject.filterKeys { it != "id" }.let { JsonObject(it).toString() }
        return json.decodeFromString(Preset.serializer(), post("/api/collections/presets/records", body))
    }

    suspend fun deletePreset(id: String) {
        execute(request("/api/collections/presets/records/$id").delete().build())
    }

    suspend fun recorded(): List<Recorded> = json.decodeFromString(
        Page.serializer(Recorded.serializer()),
        get("/api/collections/rides/records?filter=" + java.net.URLEncoder.encode("recorded=true", "UTF-8") + "&sort=-created&perPage=100&fields=id,name,summary"),
    ).items

    suspend fun deleteRoute(id: String) {
        execute(request("/api/collections/routes/records/$id").delete().build())
    }

    /** refresh the device token (valid for a year; refreshed on start). */
    suspend fun refreshToken(): String {
        val o = json.parseToJsonElement(post("/api/collections/devices/auth-refresh", "{}")).jsonObject
        return o["token"]!!.jsonPrimitive.content
    }

    @Serializable private data class Stations(val stations: List<Station> = emptyList())

    /** fuel stations along a computed ride. */
    /** a recorded real drive → a ride on the server (returns its id) */
    suspend fun uploadRecording(id: String, name: String, samples: cloud.nikt.hptm.ride.Samples): String {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("id", kotlinx.serialization.json.JsonPrimitive(id))
            put("name", kotlinx.serialization.json.JsonPrimitive(name))
            put("samples", Ride.json.encodeToJsonElement(cloud.nikt.hptm.ride.Samples.serializer(), samples))
        }
        val r = Ride.json.parseToJsonElement(post("/api/hptm/rides/recorded", body.toString()))
        return (r as kotlinx.serialization.json.JsonObject)["id"].toString().trim('"')
    }

    suspend fun poi(ride: String): POIList = json.decodeFromString(POIList.serializer(), get("/api/hptm/rides/$ride/poi"))

    suspend fun stations(ride: String): List<Station> = json.decodeFromString(Stations.serializer(), get("/api/hptm/rides/$ride/fuel")).stations

    /** schedule this phone's start (the server sends "drive" at that time). */
    suspend fun schedule(device: String, s: Scheduled) {
        post("/api/hptm/devices/$device/schedule", json.encodeToString(Scheduled.serializer(), s))
    }

    suspend fun cancelSchedule(device: String) {
        execute(request("/api/hptm/devices/$device/schedule").delete().build())
    }

    /** scheduled start from the device record (null = none). */
    suspend fun scheduled(device: String): Scheduled? {
        val o = json.parseToJsonElement(get("/api/collections/devices/records/$device")).jsonObject
        val s = o["scheduled"] as? JsonObject ?: return null
        return json.decodeFromJsonElement(Scheduled.serializer(), s).takeIf { it.ride.isNotEmpty() }
    }

    /** current command from the device record (on start, before realtime catches up). */
    suspend fun command(device: String): Command? {
        val o = json.parseToJsonElement(get("/api/collections/devices/records/$device")).jsonObject
        val c = o["command"] as? JsonObject ?: return null
        return json.decodeFromJsonElement(Command.serializer(), c)
    }
}
