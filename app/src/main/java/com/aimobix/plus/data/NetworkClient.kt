package com.aimobix.plus.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

/** Public information about the current external IP. */
data class IpInfo(
    val ip: String,
    val country: String?,
    val city: String?
)

/** A public, well-known DNS resolver shown in the server list (real latency measurement). */
data class PublicDnsServer(
    val name: String,
    val host: String
)

/**
 * Network helpers. All requests are HTTPS (except the pure TCP latency probe)
 * and no personal data is ever sent.
 */
object NetworkClient {

    val publicDnsServers: List<PublicDnsServer> = listOf(
        PublicDnsServer("Cloudflare", "1.1.1.1"),
        PublicDnsServer("Google", "8.8.8.8"),
        PublicDnsServer("Quad9", "9.9.9.9"),
        PublicDnsServer("AdGuard", "94.140.14.14"),
        PublicDnsServer("OpenDNS", "208.67.222.222")
    )

    /**
     * Fetches public IP + approximate location over HTTPS.
     * Primary: https://ipwho.is  (free, no key, HTTPS)
     * Fallback: https://api.ipify.org (IP only)
     */
    suspend fun fetchPublicIp(): Result<IpInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL("https://ipwho.is/").openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.requestMethod = "GET"
            try {
                if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                if (!json.optBoolean("success", true)) throw IllegalStateException("lookup failed")
                IpInfo(
                    ip = json.getString("ip"),
                    country = json.optString("country", "").ifBlank { null },
                    city = json.optString("city", "").ifBlank { null }
                )
            } finally {
                conn.disconnect()
            }
        }.recoverCatching { primaryError ->
            // Fallback endpoint, IP only
            val conn = URL("https://api.ipify.org/?format=json").openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.requestMethod = "GET"
            try {
                if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                IpInfo(json.getString("ip"), null, null)
            } catch (e: Exception) {
                primaryError.addSuppressed(e)
                throw primaryError
            } finally {
                conn.disconnect()
            }
        }
    }

    /**
     * Real latency probe: measures TCP handshake time to host:port.
     * Returns null when the host is unreachable within [timeoutMs].
     */
    suspend fun measureLatency(host: String, port: Int = 53, timeoutMs: Int = 3000): Long? =
        withContext(Dispatchers.IO) {
            runCatching {
                val start = System.nanoTime()
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), timeoutMs)
                }
                (System.nanoTime() - start) / 1_000_000
            }.getOrNull()
        }
}
