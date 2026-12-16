package cloud.nikt.hptm.server

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * realtime PocketBase: GET /api/realtime (SSE) → PB_CONNECT z clientId → POST /api/realtime z subskrypcją
 * „devices/<id>”. każda zmiana rekordu urządzenia przychodzi jako zdarzenie; wyciągamy z niego polecenie.
 * po zerwaniu łączy się ponownie (z przerwą rosnącą do minuty).
 */
class Listener(
    private val api: Api,
    private val server: () -> String,
    private val token: () -> String?,
    private val device: String,
    private val onCommand: (Command) -> Unit,
    private val onConnection: (Boolean) -> Unit = {},
) {
    private val client = api.http.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS).build()
    private val topic = "devices/$device"

    fun start(scope: CoroutineScope): Job = scope.launch {
        var backoff = 2_000L
        while (isActive) {
            val ok = connect()
            onConnection(false)
            if (ok) backoff = 2_000L
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(60_000L)
        }
    }

    /** jedno połączenie; wraca, gdy się zerwie. true = było udane połączenie. */
    private suspend fun connect(): Boolean = suspendCancellableCoroutine { cont ->
        var connected = false
        val r = Request.Builder().url(server().trimEnd('/') + "/api/realtime").header("Accept", "text/event-stream").build()
        val source = EventSources.createFactory(client).newEventSource(r, object : EventSourceListener() {
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                if (type == "PB_CONNECT") {
                    val clientId = json.parseToJsonElement(data).jsonObject["clientId"]?.jsonPrimitive?.content ?: return
                    subscribe(clientId, eventSource)
                    connected = true
                    onConnection(true)
                    return
                }
                if (type == topic) {
                    parseCommand(data)?.let(onCommand)
                }
            }

            override fun onClosed(eventSource: EventSource) { if (cont.isActive) cont.resume(connected) }
            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                if (cont.isActive) cont.resume(connected)
            }
        })
        cont.invokeOnCancellation { source.cancel() }
    }

    private fun subscribe(clientId: String, es: EventSource) {
        val body = """{"clientId":"$clientId","subscriptions":["$topic"]}"""
        val b = Request.Builder().url(server().trimEnd('/') + "/api/realtime")
            .post(body.toRequestBody("application/json".toMediaType()))
        token()?.let { b.header("Authorization", it) }
        try {
            api.http.newCall(b.build()).execute().use { if (!it.isSuccessful) es.cancel() }
        } catch (_: Exception) {
            es.cancel()
        }
    }

    companion object {
        /** Z danych zdarzenia {action, record:{command:{...}}} */
        fun parseCommand(data: String): Command? = try {
            val rec = json.parseToJsonElement(data).jsonObject["record"] as? JsonObject
            (rec?.get("command") as? JsonObject)?.let { json.decodeFromJsonElement(Command.serializer(), it) }
        } catch (_: Exception) {
            null
        }
    }
}
