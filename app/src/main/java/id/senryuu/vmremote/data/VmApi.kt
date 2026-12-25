package id.senryuu.vmremote.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

class VmApiException(message: String) : Exception(message)

class VmApi(private val baseUrl: String, private val token: String) {
    private val client = sharedClient

    private fun request(method: String, path: String, body: JSONObject? = null): JSONObject {
        val builder = Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .header("X-VM-Token", token)
        if (method == "POST") {
            builder.post((body ?: JSONObject()).toString().toRequestBody(JSON))
        } else {
            builder.get()
        }
        client.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = try {
                JSONObject(text)
            } catch (error: Exception) {
                JSONObject().put("ok", false).put("error", "Unexpected reply from the PC agent (${response.code})")
            }
            if (!response.isSuccessful || !json.optBoolean("ok", false)) {
                val message = json.optString("error").ifBlank { "Request failed (${response.code})" }
                throw VmApiException(message)
            }
            return json
        }
    }

    fun status(): AgentStatus {
        val json = request("GET", "/api/status")
        return AgentStatus(
            name = json.optString("name", "PC"),
            version = json.optString("version", ""),
            user = json.optString("user", ""),
        )
    }

    fun state(): VmStateModel = parseState(request("GET", "/api/state"))

    fun set(param: String, value: Float) {
        request("POST", "/api/set", JSONObject().put("param", param).put("value", value.toDouble()))
    }

    fun setMany(changes: List<Pair<String, Float>>) {
        val array = JSONArray()
        for ((param, value) in changes) {
            array.put(JSONObject().put("param", param).put("value", value.toDouble()))
        }
        request("POST", "/api/set", JSONObject().put("changes", array))
    }

    fun setText(param: String, value: String) {
        request("POST", "/api/text", JSONObject().put("param", param).put("value", value))
    }

    fun devices(): DeviceLists {
        val json = request("GET", "/api/devices")
        return DeviceLists(
            inputs = parseDevices(json.optJSONArray("inputs")),
            outputs = parseDevices(json.optJSONArray("outputs")),
        )
    }

    fun setDevice(kind: String, index: Int, driver: String, name: String) {
        request(
            "POST",
            "/api/device",
            JSONObject().put("kind", kind).put("index", index).put("driver", driver).put("name", name),
        )
    }

    fun fx(target: String, on: Boolean? = null, ab: Boolean? = null) {
        val body = JSONObject().put("target", target)
        if (on != null) body.put("on", on)
        if (ab != null) body.put("ab", ab)
        request("POST", "/api/fx", body)
    }

    fun latestApp(): AppRelease = parseAppRelease(request("GET", "/api/app/latest"))

    fun apps(): List<AppSession> = parseApps(request("GET", "/api/apps"))

    fun setAppVolume(virtual: Int, pid: Int, volume: Float? = null, mute: Boolean? = null) {
        val body = JSONObject().put("virtual", virtual).put("pid", pid)
        if (volume != null) body.put("volume", volume.toDouble())
        if (mute != null) body.put("mute", mute)
        request("POST", "/api/appvol", body)
    }

    fun downloadApp(path: String, dest: File, onProgress: (Long, Long) -> Unit) {
        val url = if (path.startsWith("http://") || path.startsWith("https://")) path else baseUrl.trimEnd('/') + path
        val builder = Request.Builder()
            .url(url)
            .header("X-VM-Token", token)
        val response = try {
            // The APK is ~17 MB; give the transfer its own, longer timeouts.
            client.newBuilder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .callTimeout(180, TimeUnit.SECONDS)
                .build()
                .newCall(builder.build())
                .execute()
        } catch (error: IOException) {
            throw VmApiException("Can't reach the PC agent at $baseUrl")
        }
        response.use { result ->
            if (!result.isSuccessful) {
                val text = result.body?.string().orEmpty()
                val message = try {
                    JSONObject(text).optString("error", "")
                } catch (error: Exception) {
                    ""
                }
                throw VmApiException(message.ifBlank { "Download failed (HTTP ${result.code})" })
            }
            val body = result.body ?: throw VmApiException("Empty download")
            val total = body.contentLength().takeIf { it > 0 } ?: -1L
            dest.parentFile?.mkdirs()
            val temp = File(dest.parentFile, dest.name + ".part")
            var lastPercent = -1
            body.byteStream().use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        val percent = if (total > 0) ((done * 100) / total).toInt() else 0
                        if (percent != lastPercent) {
                            lastPercent = percent
                            onProgress(done, total)
                        }
                    }
                }
            }
            if (dest.exists()) dest.delete()
            if (!temp.renameTo(dest)) {
                temp.delete()
                throw VmApiException("Could not save update file")
            }
            onProgress(dest.length(), dest.length())
        }
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()

        // One shared client so every call reuses keep-alive connections and threads;
        // creating a client per request leaked threads/sockets while dragging faders.
        private val sharedClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(35, TimeUnit.SECONDS)
            .build()
    }
}

data class AgentStatus(
    val name: String,
    val version: String,
    val user: String,
)

data class FxState(
    val reverbOn: Boolean,
    val reverbAB: Boolean,
    val delayOn: Boolean,
    val delayAB: Boolean,
)

data class StripState(
    val index: Int,
    val label: String,
    val device: String,
    val physical: Boolean,
    val gain: Float,
    val mute: Boolean,
    val solo: Boolean,
    val mono: Boolean,
    val mc: Boolean,
    val eqOn: Boolean,
    val eqAb: Boolean,
    val routes: List<Boolean>,
    val postReverb: Boolean,
    val postDelay: Boolean,
    val postFx1: Boolean,
    val postFx2: Boolean,
    val comp: Float,
    val gate: Float,
    val denoiser: Float,
    val eqGain1: Float,
    val eqGain2: Float,
    val eqGain3: Float,
    val audibility: Float,
    val panX: Float,
    val panY: Float,
    val colorX: Float,
    val colorY: Float,
    val reverb: Float,
    val delay: Float,
    val fx1: Float,
    val fx2: Float,
    val compGainIn: Float,
    val compRatio: Float,
    val compThreshold: Float,
    val compAttack: Float,
    val compRelease: Float,
    val compKnee: Float,
    val compGainOut: Float,
    val compMakeUp: Boolean,
    val gateThreshold: Float,
    val gateDamping: Float,
    val gateBPSidechain: Float,
    val gateAttack: Float,
    val gateHold: Float,
    val gateRelease: Float,
    val denoiserThreshold: Float,
    val denoiserBypass: Boolean,
    val denoiserLearn: Boolean,
)

data class BusState(
    val index: Int,
    val label: String,
    val device: String,
    val gain: Float,
    val mute: Boolean,
    val mono: Int,
    val eqOn: Boolean,
    val eqAb: Boolean,
    val mode: String,
    val returnReverb: Float,
    val returnDelay: Float,
    val returnFx1: Float,
    val returnFx2: Float,
    val limit: Float,
    val sel: Boolean,
    val monitor: Boolean,
)

data class VmStateModel(
    val running: Boolean,
    val type: Int,
    val version: String,
    val error: String,
    val strips: List<StripState>,
    val buses: List<BusState>,
    val fx: FxState,
)

data class VmDevice(
    val type: Int,
    val driver: String,
    val name: String,
    val id: String,
)

data class DeviceLists(
    val inputs: List<VmDevice>,
    val outputs: List<VmDevice>,
)

data class AppRelease(
    val available: Boolean,
    val versionCode: Int,
    val versionName: String,
    val size: Long,
    val notes: String,
    val publishedAt: String,
    val url: String,
)

data class AppSession(
    val virtual: Int,
    val pid: Int,
    val name: String,
    val process: String,
    val exe: String,
    val volume: Float,
    val mute: Boolean,
    val level: Float,
    val icon: String,
)

fun isTransportError(error: Throwable): Boolean = error !is VmApiException && error is IOException

private val ROUTE_KEYS = listOf("A1", "A2", "A3", "A4", "A5", "B1", "B2", "B3")

private fun JSONObject.flag(key: String): Boolean {
    return when (val value = opt(key)) {
        is Boolean -> value
        is Number -> value.toDouble() >= 0.5
        else -> false
    }
}

private fun JSONObject.num(key: String): Float = optDouble(key, 0.0).toFloat()

private fun parseDevices(array: JSONArray?): List<VmDevice> {
    if (array == null) return emptyList()
    val out = ArrayList<VmDevice>(array.length())
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val name = item.optString("name")
        if (name.isBlank()) continue
        out.add(
            VmDevice(
                type = item.optInt("type", 0),
                driver = item.optString("driver", ""),
                name = name,
                id = item.optString("id", ""),
            ),
        )
    }
    return out
}

private fun parseState(json: JSONObject): VmStateModel {
    val running = json.optBoolean("running", false)
    val type = json.optInt("type", 0)
    val strips = ArrayList<StripState>()
    val buses = ArrayList<BusState>()
    if (running) {
        val stripArray = json.optJSONArray("strips")
        if (stripArray != null) {
            for (i in 0 until stripArray.length()) {
                val item = stripArray.optJSONObject(i) ?: continue
                strips.add(
                    StripState(
                        index = item.optInt("index", i),
                        label = item.optString("label"),
                        device = item.optString("device"),
                        physical = item.optBoolean("physical", false),
                        gain = item.num("gain"),
                        mute = item.flag("Mute"),
                        solo = item.flag("Solo"),
                        mono = item.flag("Mono"),
                        mc = item.flag("MC"),
                        eqOn = item.flag("EQ.on"),
                        eqAb = item.flag("EQ.AB"),
                        routes = ROUTE_KEYS.map { item.flag(it) },
                        postReverb = item.flag("PostReverb"),
                        postDelay = item.flag("PostDelay"),
                        postFx1 = item.flag("PostFx1"),
                        postFx2 = item.flag("PostFx2"),
                        comp = item.num("Comp"),
                        gate = item.num("Gate"),
                        denoiser = item.num("Denoiser"),
                        eqGain1 = item.num("EQGain1"),
                        eqGain2 = item.num("EQGain2"),
                        eqGain3 = item.num("EQGain3"),
                        audibility = item.num("Audibility"),
                        panX = item.num("Pan_x"),
                        panY = item.num("Pan_y"),
                        colorX = item.num("Color_x"),
                        colorY = item.num("Color_y"),
                        reverb = item.num("Reverb"),
                        delay = item.num("Delay"),
                        fx1 = item.num("Fx1"),
                        fx2 = item.num("Fx2"),
                        compGainIn = item.num("Comp.GainIn"),
                        compRatio = item.num("Comp.Ratio"),
                        compThreshold = item.num("Comp.Threshold"),
                        compAttack = item.num("Comp.Attack"),
                        compRelease = item.num("Comp.Release"),
                        compKnee = item.num("Comp.Knee"),
                        compGainOut = item.num("Comp.GainOut"),
                        compMakeUp = item.flag("Comp.MakeUp"),
                        gateThreshold = item.num("Gate.Threshold"),
                        gateDamping = item.num("Gate.Damping"),
                        gateBPSidechain = item.num("Gate.BPSidechain"),
                        gateAttack = item.num("Gate.Attack"),
                        gateHold = item.num("Gate.Hold"),
                        gateRelease = item.num("Gate.Release"),
                        denoiserThreshold = item.num("Denoiser.Threshold"),
                        denoiserBypass = item.flag("Denoiser.Bypass"),
                        denoiserLearn = item.flag("Denoiser.Learn"),
                    ),
                )
            }
        }
        val busArray = json.optJSONArray("buses")
        if (busArray != null) {
            for (i in 0 until busArray.length()) {
                val item = busArray.optJSONObject(i) ?: continue
                buses.add(
                    BusState(
                        index = item.optInt("index", i),
                        label = item.optString("label"),
                        device = item.optString("device"),
                        gain = item.num("gain"),
                        mute = item.flag("mute"),
                        mono = item.optInt("mono", 0),
                        eqOn = item.flag("eqon"),
                        eqAb = item.flag("eqab"),
                        mode = item.optString("mode", "normal"),
                        returnReverb = item.num("ReturnReverb"),
                        returnDelay = item.num("ReturnDelay"),
                        returnFx1 = item.num("ReturnFx1"),
                        returnFx2 = item.num("ReturnFx2"),
                        limit = item.num("Limit"),
                        sel = item.flag("sel"),
                        monitor = item.flag("monitor"),
                    ),
                )
            }
        }
    }
    val fxObj = json.optJSONObject("fx") ?: JSONObject()
    return VmStateModel(
        running = running,
        type = type,
        version = json.optString("version", ""),
        error = json.optString("error", ""),
        strips = strips,
        buses = buses,
        fx = FxState(
            reverbOn = fxObj.optBoolean("reverbOn", false),
            reverbAB = fxObj.optBoolean("reverbAB", false),
            delayOn = fxObj.optBoolean("delayOn", false),
            delayAB = fxObj.optBoolean("delayAB", false),
        ),
    )
}

private fun parseApps(json: JSONObject): List<AppSession> {
    val array = json.optJSONArray("apps") ?: return emptyList()
    val out = ArrayList<AppSession>(array.length())
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val pid = item.optInt("pid", 0)
        if (pid <= 0) continue
        out.add(
            AppSession(
                virtual = item.optInt("virtual", 0),
                pid = pid,
                name = item.optString("name").ifBlank { "App $pid" },
                process = item.optString("process", ""),
                exe = item.optString("exe", ""),
                volume = item.optDouble("volume", 100.0).toFloat().coerceIn(0f, 100f),
                mute = item.flag("mute"),
                level = item.optDouble("level", 0.0).toFloat().coerceIn(0f, 1f),
                icon = item.optString("icon", ""),
            ),
        )
    }
    return out
}

private fun parseAppRelease(json: JSONObject) = AppRelease(
    available = json.optBoolean("available", false),
    versionCode = json.optInt("versionCode", 0),
    versionName = json.optString("versionName", ""),
    size = json.optLong("size", 0L),
    notes = json.optString("notes", ""),
    publishedAt = json.optString("publishedAt", ""),
    url = json.optString("url", "/api/app/download"),
)
