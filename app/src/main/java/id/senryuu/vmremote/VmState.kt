package id.senryuu.vmremote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import id.senryuu.vmremote.data.AgentStatus
import id.senryuu.vmremote.data.AppRelease
import id.senryuu.vmremote.data.AppSession
import id.senryuu.vmremote.data.DeviceLists
import id.senryuu.vmremote.data.DiscoveredPc
import id.senryuu.vmremote.data.Discovery
import id.senryuu.vmremote.data.VmApi
import id.senryuu.vmremote.data.VmApiException
import id.senryuu.vmremote.data.VmPrefs
import id.senryuu.vmremote.data.VmStateModel
import id.senryuu.vmremote.data.isTransportError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.math.roundToInt

class VmState(private val scope: CoroutineScope, private val appContext: Context, val prefs: VmPrefs) {
    var configured by mutableStateOf(prefs.token.isNotBlank())
        private set
    var checking by mutableStateOf(false)
        private set
    var online by mutableStateOf(false)
        private set
    var status by mutableStateOf<AgentStatus?>(null)
        private set
    var lastError by mutableStateOf<String?>(null)
        private set

    var vm by mutableStateOf<VmStateModel?>(null)
        private set
    var vmError by mutableStateOf<String?>(null)
        private set
    var vmRefreshing by mutableStateOf(false)
        private set

    var busyAction by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)

    var discovering by mutableStateOf(false)
        private set
    var discovered by mutableStateOf<List<DiscoveredPc>>(emptyList())
        private set
    var discoverError by mutableStateOf<String?>(null)
        private set

    var devices by mutableStateOf<DeviceLists?>(null)
        private set
    var devicesLoading by mutableStateOf(false)
        private set
    var devicesLoaded by mutableStateOf(false)
        private set
    var devicesError by mutableStateOf<String?>(null)
        private set

    var apps by mutableStateOf<List<AppSession>>(emptyList())
        private set
    var appsError by mutableStateOf<String?>(null)
        private set

    var autoCheckUpdates by mutableStateOf(prefs.autoCheckUpdates)
        private set
    var updateChecking by mutableStateOf(false)
        private set
    var updateChecked by mutableStateOf(false)
        private set
    var updateError by mutableStateOf<String?>(null)
        private set
    var updateRelease by mutableStateOf<AppRelease?>(null)
        private set
    var updateDownloading by mutableStateOf(false)
        private set
    var updateProgress by mutableStateOf(-1)
        private set
    var updateReadyFile by mutableStateOf<File?>(null)
        private set

    private val sendJobs = HashMap<String, Job>()
    private val pendingValues = HashMap<String, Float>()
    private var refreshJob: Job? = null
    private var pendingRefresh = false
    private var appsRefreshing = false
    private var pendingAppsRefresh = false
    private val appOverrides = HashMap<String, AppOverride>()

    // Brief local echo of an app volume/mute change so the 250 ms app poll doesn't snap
    // the slider back to the old value while the POST is still in flight.
    private class AppOverride {
        var volume: Float? = null
        var mute: Boolean? = null
        var until: Long = 0L
    }

    private fun api() = VmApi(prefs.baseUrl, prefs.token)

    private fun friendly(error: Throwable, host: String = prefs.host, port: Int = prefs.port): String = when {
        error is VmApiException -> error.message ?: "Request failed"
        error is UnknownHostException -> "Can't find \"$host\" — check the PC address"
        error is SocketTimeoutException -> "The PC agent at $host:$port did not respond (are the phone and PC on the same network?)"
        error.message?.contains("timed out", ignoreCase = true) == true -> "The PC agent at $host:$port did not respond"
        else -> "Can't reach the PC agent at $host:$port — check that VM Remote is running and the phone is on the same Wi-Fi/LAN"
    }

    fun clearMessage() {
        message = null
    }

    fun discover(onResult: (DiscoveredPc?) -> Unit = {}) {
        if (discovering) return
        discovering = true
        discoverError = null
        discovered = emptyList()
        scope.launch {
            val list = withContext(Dispatchers.IO) { Discovery.find(extraHost = prefs.host) }
            discovered = list
            discovering = false
            if (list.isEmpty()) {
                discoverError = "No PC found. Start VM Remote on the PC and keep the phone on the same Wi-Fi."
                onResult(null)
            } else {
                onResult(list.first())
            }
        }
    }

    fun connect(hostInput: String, portInput: String, tokenInput: String, onResult: (String?) -> Unit) {
        if (checking) return
        val cleanHost = hostInput.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        val cleanPort = portInput.trim().toIntOrNull()
        val cleanToken = tokenInput.trim()
        if (cleanHost.isBlank()) { onResult("Enter the PC's IP address"); return }
        if (cleanHost.any { it.isWhitespace() } || cleanHost.contains('/')) { onResult("Enter only the IP address or host name, e.g. 192.168.0.9"); return }
        if (cleanPort == null || cleanPort !in 1..65535) { onResult("Enter a valid port (default 8789)"); return }
        if (cleanToken.isBlank()) { onResult("Enter the pairing code shown in the VM Remote window"); return }

        checking = true
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                try {
                    VmApi("http://$cleanHost:$cleanPort", cleanToken).status()
                    null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    friendly(e, cleanHost, cleanPort)
                }
            }
            checking = false
            if (error != null) {
                onResult(error)
                return@launch
            }
            prefs.host = cleanHost
            prefs.port = cleanPort
            prefs.token = cleanToken
            resetUpdateState()
            vm = null
            vmError = null
            devices = null
            devicesLoaded = false
            devicesError = null
            configured = true
            refreshStatus()
            refreshState(quiet = false)
            onResult(null)
        }
    }

    fun disconnect() {
        prefs.clearConnection()
        configured = false
        online = false
        status = null
        lastError = null
        vm = null
        vmError = null
        busyAction = null
        message = null
        devices = null
        devicesLoaded = false
        devicesError = null
        apps = emptyList()
        appsError = null
        appOverrides.clear()
        sendJobs.values.forEach { it.cancel() }
        sendJobs.clear()
        pendingValues.clear()
        refreshJob?.cancel()
        resetUpdateState()
    }

    private fun resetUpdateState() {
        updateChecking = false
        updateChecked = false
        updateError = null
        updateRelease = null
        updateDownloading = false
        updateProgress = -1
        updateReadyFile = null
    }

    fun refreshStatus() {
        if (!configured) return
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { api().status() }
                status = result
                online = true
                lastError = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                online = false
                lastError = friendly(e)
            }
        }
    }

    fun refreshState(quiet: Boolean = true) {
        if (!configured) return
        if (vmRefreshing) {
            pendingRefresh = true
            return
        }
        vmRefreshing = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { api().state() }
                vm = result
                vmError = null
                if (!quiet) {
                    online = true
                    lastError = null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vmError = friendly(e)
                if (isTransportError(e)) online = false
            } finally {
                vmRefreshing = false
                if (pendingRefresh) {
                    pendingRefresh = false
                    refreshState(quiet = true)
                }
            }
        }
    }

    private fun scheduleStateRefresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            delay(130)
            refreshState(quiet = true)
        }
    }

    fun setFloat(param: String, value: Float, immediate: Boolean = false) {
        if (!configured) return
        pendingValues[param] = (value * 10f).roundToInt() / 10f
        // One sender per parameter: the in-flight request finishes on its own and then
        // picks up the latest queued value. Cancelling the send mid-drag used to surface
        // CancellationException as a bogus "Can't reach the PC agent" snackbar.
        if (sendJobs[param]?.isActive == true) return
        val job = scope.launch {
            try {
                if (!immediate) delay(120)
                while (true) {
                    val latest = pendingValues.remove(param) ?: break
                    withContext(Dispatchers.IO) { api().set(param, latest) }
                    scheduleStateRefresh()
                }
            } catch (e: CancellationException) {
                pendingValues.remove(param)
                throw e
            } catch (e: Exception) {
                pendingValues.remove(param)
                if (isTransportError(e)) online = false
                message = friendly(e)
            } finally {
                if (sendJobs[param] === coroutineContext[Job]) sendJobs.remove(param)
            }
        }
        sendJobs[param] = job
    }

    fun flushFloat(param: String, value: Float) {
        setFloat(param, value, immediate = true)
    }

    fun refreshApps() {
        if (!configured) return
        if (appsRefreshing) {
            pendingAppsRefresh = true
            return
        }
        appsRefreshing = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { api().apps() }
                val now = SystemClock.elapsedRealtime()
                val iterator = appOverrides.entries.iterator()
                while (iterator.hasNext()) {
                    if (iterator.next().value.until <= now) iterator.remove()
                }
                apps = result.map { app ->
                    val override = appOverrides["${app.virtual}:${app.pid}"] ?: return@map app
                    app.copy(
                        volume = override.volume ?: app.volume,
                        mute = override.mute ?: app.mute,
                    )
                }
                appsError = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                appsError = friendly(e)
                if (isTransportError(e)) online = false
            } finally {
                appsRefreshing = false
                if (pendingAppsRefresh) {
                    pendingAppsRefresh = false
                    refreshApps()
                }
            }
        }
    }

    private fun setAppOverride(virtual: Int, pid: Int, volume: Float? = null, mute: Boolean? = null) {
        val override = appOverrides.getOrPut("$virtual:$pid") { AppOverride() }
        if (volume != null) override.volume = volume
        if (mute != null) override.mute = mute
        override.until = SystemClock.elapsedRealtime() + 1500
    }

    fun setAppVolume(virtual: Int, pid: Int, volume: Float, immediate: Boolean = false) {
        if (!configured) return
        val key = "app:$virtual:$pid"
        val snapped = (volume * 10f).roundToInt() / 10f
        pendingValues[key] = snapped
        setAppOverride(virtual, pid, volume = snapped)
        // Same single-flight sender as setFloat: never cancel an in-flight request mid-drag.
        if (sendJobs[key]?.isActive == true) return
        val job = scope.launch {
            try {
                if (!immediate) delay(120)
                while (true) {
                    val latest = pendingValues.remove(key) ?: break
                    withContext(Dispatchers.IO) { api().setAppVolume(virtual, pid, volume = latest) }
                    setAppOverride(virtual, pid, volume = latest)
                }
            } catch (e: CancellationException) {
                pendingValues.remove(key)
                throw e
            } catch (e: Exception) {
                pendingValues.remove(key)
                appOverrides.remove("$virtual:$pid")
                if (isTransportError(e)) online = false
                message = friendly(e)
            } finally {
                if (sendJobs[key] === coroutineContext[Job]) sendJobs.remove(key)
            }
        }
        sendJobs[key] = job
    }

    fun setAppMute(virtual: Int, pid: Int, mute: Boolean) {
        if (!configured) return
        setAppOverride(virtual, pid, mute = mute)
        apps = apps.map {
            if (it.virtual == virtual && it.pid == pid) it.copy(mute = mute) else it
        }
        scope.launch {
            try {
                withContext(Dispatchers.IO) { api().setAppVolume(virtual, pid, mute = mute) }
                // Extend the echo so a poll sent before this request can't flip the button back.
                setAppOverride(virtual, pid, mute = mute)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                appOverrides.remove("$virtual:$pid")
                if (isTransportError(e)) online = false
                message = friendly(e)
            }
        }
    }

    fun setTextParam(param: String, value: String, success: String = "") {
        if (!configured || busyAction != null) return
        busyAction = "text:$param"
        scope.launch {
            try {
                withContext(Dispatchers.IO) { api().setText(param, value) }
                if (success.isNotEmpty()) message = success
                refreshState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = friendly(e)
            } finally {
                busyAction = null
            }
        }
    }

    fun setBusMode(busIndex: Int, mode: String) {
        if (!configured || busyAction != null) return
        busyAction = "mode:$busIndex"
        scope.launch {
            try {
                // Only the target flag may be written: sending mode.normal=0 resets Voicemeeter to Normal.
                withContext(Dispatchers.IO) { api().set("Bus[$busIndex].mode.$mode", 1f) }
                refreshState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = friendly(e)
            } finally {
                busyAction = null
            }
        }
    }

    fun setFx(target: String, on: Boolean? = null, ab: Boolean? = null) {
        if (!configured || busyAction != null) return
        busyAction = "fx:$target"
        scope.launch {
            try {
                withContext(Dispatchers.IO) { api().fx(target, on, ab) }
                refreshState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = friendly(e)
            } finally {
                busyAction = null
            }
        }
    }

    fun loadDevices(force: Boolean = false) {
        if (!configured || devicesLoading) return
        if (devicesLoaded && !force) return
        devicesLoading = true
        devicesError = null
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { api().devices() }
                devices = result
                devicesLoaded = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                devicesError = friendly(e)
            } finally {
                devicesLoading = false
            }
        }
    }

    fun applyDevice(kind: String, index: Int, driver: String, name: String, label: String) {
        if (!configured || busyAction != null) return
        busyAction = "device:$kind:$index"
        scope.launch {
            try {
                withContext(Dispatchers.IO) { api().setDevice(kind, index, driver, name) }
                message = "$label device changed"
                refreshState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = friendly(e)
            } finally {
                busyAction = null
            }
        }
    }

    fun changeAutoCheckUpdates(value: Boolean) {
        autoCheckUpdates = value
        prefs.autoCheckUpdates = value
    }

    fun checkAppUpdate(manual: Boolean = true) {
        if (!configured || updateChecking || updateDownloading) return
        updateChecking = true
        updateError = null
        scope.launch {
            try {
                val release = withContext(Dispatchers.IO) { api().latestApp() }
                updateRelease = release
                updateChecked = true
                online = true
                if (manual) {
                    message = when {
                        !release.available -> "No app build is published on the PC yet"
                        release.versionCode > BuildConfig.VERSION_CODE -> "Update available: ${release.versionName} (build ${release.versionCode})"
                        else -> "You're on the latest version"
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                updateError = friendly(error)
                if (manual) message = updateError
            } finally {
                updateChecking = false
            }
        }
    }

    fun downloadAppUpdate() {
        val release = updateRelease ?: return
        if (!release.available || updateDownloading) return
        if (release.versionCode <= BuildConfig.VERSION_CODE) return
        updateError = null
        val dest = File(File(appContext.cacheDir, "updates"), "vm-remote-${release.versionCode}.apk")
        if (dest.exists() && release.size > 0 && dest.length() == release.size) {
            updateReadyFile = dest
            installAppUpdate()
            return
        }
        updateDownloading = true
        updateProgress = 0
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    dest.parentFile?.listFiles()?.forEach { file ->
                        if (file.name.startsWith("vm-remote-") && file != dest) file.delete()
                    }
                    api().downloadApp(release.url, dest) { done, total ->
                        updateProgress = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
                    }
                }
                updateReadyFile = dest
                updateProgress = 100
                installAppUpdate()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                updateError = friendly(error)
                updateProgress = -1
            } finally {
                updateDownloading = false
            }
        }
    }

    fun installAppUpdate() {
        val file = updateReadyFile ?: return
        if (!file.exists()) {
            updateReadyFile = null
            updateError = "Update file is missing. Download it again."
            return
        }
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            message = "Allow VM Remote to install apps, then tap Install update again"
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
            } catch (error: Exception) {
                updateError = "Could not open install permission settings"
            }
            return
        }
        try {
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        } catch (error: Exception) {
            updateError = error.message ?: "Could not start the installer"
        }
    }

    companion object {
        val BUS_MODES = listOf(
            "normal", "amix", "bmix", "repeat", "composite", "tvmix",
            "upmix21", "upmix41", "upmix61", "centeronly", "lfeonly",
            "rearonly", "leftonly", "rightonly",
        )
    }
}
