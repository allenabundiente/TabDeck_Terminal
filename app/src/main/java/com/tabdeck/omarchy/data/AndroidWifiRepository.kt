package com.tabdeck.omarchy.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.tabdeck.omarchy.domain.WifiRepository
import com.tabdeck.omarchy.model.PermissionState
import com.tabdeck.omarchy.model.PingResult
import com.tabdeck.omarchy.model.WifiDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Wi-Fi diagnostics. Handles denied permissions and disabled location without
 * crashing: it reports the cause in WifiDiagnostics.error instead.
 */
class AndroidWifiRepository(context: Context) : WifiRepository {

    private val appContext = context.applicationContext
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    override suspend fun snapshot(): WifiDiagnostics = withContext(Dispatchers.IO) {
        val hasFine = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val locationEnabled = try {
            locationManager.isLocationEnabled
        } catch (_: Exception) {
            false
        }

        var ip: String? = null
        var gateway: String? = null
        var dns: List<String> = emptyList()
        var wifiConnected: Boolean? = null
        try {
            val network = connectivityManager.activeNetwork
            val props = network?.let { connectivityManager.getLinkProperties(it) }
            val caps = network?.let { connectivityManager.getNetworkCapabilities(it) }
            wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            ip = props?.linkAddresses
                ?.firstOrNull { it.address is Inet4Address && !it.address.isLoopbackAddress }
                ?.address?.hostAddress
            gateway = props?.routes
                ?.firstOrNull { it.isDefaultRoute }
                ?.gateway?.hostAddress
            dns = props?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty()
        } catch (_: Exception) {
            // Leave fields null.
        }

        var ssid: String? = null
        var rssi: Int? = null
        var linkSpeed: Int? = null
        var band: String? = null
        var error: String? = null

        if (!hasFine) {
            error = "Location permission denied. Grant it to read SSID and signal."
        } else if (!locationEnabled) {
            error = "Location is off. Turn it on to read SSID and signal."
        } else {
            try {
                val info = wifiManager.connectionInfo
                if (info != null) {
                    val rawSsid = info.ssid
                    if (!rawSsid.isNullOrBlank() && rawSsid != "<unknown ssid>") {
                        ssid = rawSsid.removeSurrounding("\"")
                    }
                    if (info.rssi != 0 && info.rssi != -127) rssi = info.rssi
                    if (info.linkSpeed > 0) linkSpeed = info.linkSpeed
                    band = when {
                        info.frequency in 2400..2500 -> "2.4 GHz"
                        info.frequency in 4900..5900 -> "5 GHz"
                        info.frequency in 5925..7125 -> "6 GHz"
                        else -> null
                    }
                }
                if (wifiConnected == false) error = "Not connected to Wi-Fi."
            } catch (e: SecurityException) {
                error = "Android blocked Wi-Fi details: ${e.message ?: "permission denied"}"
            } catch (e: Exception) {
                error = "Wi-Fi read failed: ${e.message ?: "unknown error"}"
            }
        }

        WifiDiagnostics(
            ssid = ssid,
            rssiDbm = rssi,
            linkSpeedMbps = linkSpeed,
            bandLabel = band,
            ipAddress = ip,
            gateway = gateway,
            dnsServers = dns,
            permissionState = if (hasFine) PermissionState.GRANTED else PermissionState.DENIED,
            locationEnabled = locationEnabled,
            wifiConnected = wifiConnected,
            error = error,
        )
    }

    /**
     * Tries ICMP ping first (via the system ping binary), then a TCP connect
     * check. Returns the method used so the UI never claims ICMP when it was TCP.
     */
    override suspend fun ping(host: String): PingResult = withContext(Dispatchers.IO) {
        val icmp = tryIcmpPing(host)
        if (icmp.latencyMs != null) return@withContext icmp
        val tcp = tryTcpConnect(host, 443) ?: tryTcpConnect(host, 80)
        if (tcp != null) return@withContext tcp
        PingResult(
            latencyMs = null,
            method = null,
            error = icmp.error ?: "Host $host did not answer ICMP or TCP 443/80.",
        )
    }

    private fun tryIcmpPing(host: String): PingResult {
        return try {
            val process = ProcessBuilder("/system/bin/ping", "-c", "1", "-W", "2", host)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val finished = process.waitFor()
            val match = Regex("time=([0-9.]+)\\s*ms").find(output)
            if (finished == 0 && match != null) {
                PingResult(latencyMs = match.groupValues[1].toFloatOrNull(), method = "ICMP")
            } else {
                PingResult(error = "ICMP ping failed (exit $finished)")
            }
        } catch (e: Exception) {
            PingResult(error = "ICMP ping unavailable: ${e.message ?: "error"}")
        }
    }

    private fun tryTcpConnect(host: String, port: Int): PingResult? {
        return try {
            val start = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), 1500)
            }
            val ms = (System.nanoTime() - start) / 1_000_000f
            PingResult(latencyMs = ms, method = "TCP:$port")
        } catch (_: Exception) {
            null
        }
    }
}
