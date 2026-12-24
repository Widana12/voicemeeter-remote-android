package id.senryuu.vmremote.data

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class DiscoveredPc(
    val name: String,
    val address: String,
    val port: Int,
    val version: String = "",
)

object Discovery {
    const val DISCOVERY_PORT = 8797
    private const val PROBE = "VMREMOTE_DISCOVER_V1"
    private const val DEFAULT_PORT = 8789

    fun find(timeoutMs: Int = 1600, extraHost: String = ""): List<DiscoveredPc> {
        val found = LinkedHashMap<String, DiscoveredPc>()
        for (pc in broadcast(timeoutMs)) found.putIfAbsent(pc.address, pc)
        if (found.isEmpty()) {
            // Some access points drop UDP broadcasts, so fall back to a quick /24 ping sweep.
            for (pc in sweep(DEFAULT_PORT, extraHost)) found.putIfAbsent(pc.address, pc)
        }
        return found.values.toList()
    }

    private fun broadcast(timeoutMs: Int): List<DiscoveredPc> {
        val found = LinkedHashMap<String, DiscoveredPc>()
        val prefixes = localPrefixes()
        val targets = LinkedHashSet<String>()
        targets.add("255.255.255.255")
        for (prefix in prefixes) targets.add("$prefix.255")
        try {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 200
                val probe = PROBE.toByteArray(Charsets.UTF_8)
                val started = System.currentTimeMillis()
                var lastSend = 0L
                while (System.currentTimeMillis() - started < timeoutMs) {
                    if (System.currentTimeMillis() - lastSend >= 450) {
                        lastSend = System.currentTimeMillis()
                        for (target in targets) {
                            try {
                                socket.send(DatagramPacket(probe, probe.size, InetAddress.getByName(target), DISCOVERY_PORT))
                            } catch (_: Exception) {
                            }
                        }
                    }
                    val buffer = ByteArray(2048)
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    } catch (_: Exception) {
                        break
                    }
                    val sender = packet.address?.hostAddress ?: continue
                    val pc = parseReply(String(buffer, 0, packet.length, Charsets.UTF_8), sender) ?: continue
                    found.putIfAbsent(pc.address, pc)
                }
            }
        } catch (_: Exception) {
        }
        return found.values.toList()
    }

    private fun parseReply(text: String, sender: String): DiscoveredPc? {
        return try {
            val json = JSONObject(text)
            if (json.optString("app") != "vm-remote-agent") return null
            val port = json.optInt("port", 0)
            if (port !in 1..65535) return null
            DiscoveredPc(
                name = json.optString("name").ifBlank { sender },
                address = sender,
                port = port,
                version = json.optString("version"),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun sweep(port: Int, extraHost: String): List<DiscoveredPc> {
        val prefixes = LinkedHashSet<String>()
        prefixes.addAll(localPrefixes())
        prefixes.addAll(prefixOf(extraHost))
        if (prefixes.isEmpty()) return emptyList()
        val hosts = ArrayList<String>()
        for (prefix in prefixes) for (i in 1..254) hosts.add("$prefix.$i")
        val pool = Executors.newFixedThreadPool(48)
        try {
            val futures = pool.invokeAll(hosts.map { host -> Callable { ping(host, port) } }, 2600, TimeUnit.MILLISECONDS)
            return futures.mapNotNull { future ->
                try {
                    if (future.isDone && !future.isCancelled) future.get() else null
                } catch (_: Exception) {
                    null
                }
            }
        } catch (_: Exception) {
            return emptyList()
        } finally {
            pool.shutdownNow()
        }
    }

    private fun ping(host: String, port: Int): DiscoveredPc? {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), 180)
                socket.soTimeout = 250
                val out = socket.getOutputStream()
                out.write("GET /ping HTTP/1.0\r\nHost: $host\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                out.flush()
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val text = StringBuilder()
                while (text.length <= 1024) {
                    val line = reader.readLine() ?: break
                    text.append(line)
                    if (line == "}") break
                }
                val body = text.toString().substringAfter("{", "")
                if (body.isEmpty()) return null
                val json = JSONObject("{$body")
                if (json.optString("app") != "vm-agent") return null
                DiscoveredPc(
                    name = json.optString("name").ifBlank { host },
                    address = host,
                    port = port,
                    version = json.optString("version"),
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun localPrefixes(): List<String> {
        val prefixes = LinkedHashSet<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (nif in interfaces) {
                if (!nif.isUp || nif.isLoopback) continue
                for (address in nif.inetAddresses) {
                    if (address !is Inet4Address || address.isLoopbackAddress) continue
                    prefixes.addAll(prefixOf(address.hostAddress ?: continue))
                }
            }
        } catch (_: Exception) {
        }
        return prefixes.toList()
    }

    private fun prefixOf(host: String): List<String> {
        val parts = host.trim().split(".")
        if (parts.size != 4) return emptyList()
        val octets = parts.map { it.toIntOrNull() ?: return emptyList() }
        if (octets.any { it !in 0..255 }) return emptyList()
        return listOf("${octets[0]}.${octets[1]}.${octets[2]}")
    }
}
