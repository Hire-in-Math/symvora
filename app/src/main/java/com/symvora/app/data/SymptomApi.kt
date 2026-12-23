package com.symvora.app.data

import com.symvora.app.BuildConfig
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A failure with a message that is ready to show. */
class ApiException(message: String) : Exception(message)

interface SymptomApi {
    /** Returns null when the server recognised a crisis instead of a symptom. */
    suspend fun check(symptoms: String, age: Age?, duration: Duration?, severity: Severity?): Answer?
    suspend fun report(reason: String, answer: Answer)
}

/** Tests swap this for a fake. */
object Services {
    var api: SymptomApi = HttpSymptomApi(BuildConfig.SERVER)
}

class HttpSymptomApi(private val server: String) : SymptomApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .build()

    override suspend fun check(symptoms: String, age: Age?, duration: Duration?, severity: Severity?): Answer? {
        val json = post(
            "/api/check",
            JSONObject()
                .put("symptoms", symptoms)
                .putOpt("age", age?.key)
                .putOpt("duration", duration?.key)
                .putOpt("severity", severity?.key),
        )
        if (json.optBoolean("crisis")) return null
        return try {
            Answer.fromJson(json)
        } catch (e: JSONException) {
            throw ApiException(TRY_AGAIN)
        } catch (e: NoSuchElementException) {
            throw ApiException(TRY_AGAIN)
        }
    }

    override suspend fun report(reason: String, answer: Answer) {
        post("/api/report", JSONObject().put("reason", reason).put("answer", answer.toJson().toString()))
    }

    private suspend fun post(path: String, body: JSONObject): JSONObject {
        val request = Request.Builder()
            .url(server + path)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        val (code, text) = try {
            client.newCall(request).read()
        } catch (e: IOException) {
            throw ApiException("Couldn't reach Symvora. Check your internet connection and try again.")
        }
        val json = try {
            JSONObject(text)
        } catch (e: JSONException) {
            JSONObject()
        }
        if (code == 429) throw ApiException(json.optString("error").ifEmpty { "Too many checks at once. Wait a minute, then try again." })
        if (code !in 200..299) throw ApiException(json.optString("error").ifEmpty { TRY_AGAIN })
        return json
    }

    private suspend fun Call.read(): Pair<Int, String> = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val result = response.use { it.code to (it.body?.string() ?: "") }
                    if (cont.isActive) cont.resume(result)
                } catch (e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }
            }
        })
    }

    private companion object {
        const val TRY_AGAIN = "The check did not go through. Try again in a minute."
    }
}
