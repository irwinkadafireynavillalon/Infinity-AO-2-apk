package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import com.example.data.local.InfinitySettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.security.Security
import java.util.concurrent.atomic.AtomicBoolean

data class LiveNetworkEnvironment(
    val isConnected: Boolean = false,
    val transportLabel: String = "Sin red",
    val isVpnActive: Boolean = false,
    val isPrivateDnsActive: Boolean = false,
    val privateDnsServer: String = "",
    val dnsServers: List<String> = emptyList(),
    val interfaceName: String = "",
    val linkSpeedMbps: Int = 0,
    val validated: Boolean = false,
    val metered: Boolean = false,
    val generationEpoch: Long = 0L,
    val lastEventNote: String = "Inicializado"
) {
    fun shortSummary(): String {
        val dnsDesc = when {
            isPrivateDnsActive && privateDnsServer.isNotBlank() -> "DoT:$privateDnsServer"
            isPrivateDnsActive -> "DNS Privado OS"
            dnsServers.isNotEmpty() -> dnsServers.take(2).joinToString(",")
            else -> "Sin DNS"
        }
        val vpnTag = if (isVpnActive) " · VPN" else ""
        return "$transportLabel$vpnTag · $dnsDesc"
    }
}

class InfinityEnvironmentObserver private constructor(private val appContext: Context) {

    private val cm: ConnectivityManager? =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _networkEnv = MutableStateFlow(LiveNetworkEnvironment())
    val networkEnv: StateFlow<LiveNetworkEnvironment> = _networkEnv.asStateFlow()

    private val callbackRegistered = AtomicBoolean(false)

    private val defaultCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            flushJvmDnsCacheSafely()
            refreshSnapshot("Red disponible")
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            refreshSnapshot("Capacidades/VPN actualizadas", network, networkCapabilities, null)
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
            flushJvmDnsCacheSafely()
            refreshSnapshot("DNS/Interfaz actualizados", network, null, linkProperties)
        }

        override fun onLost(network: Network) {
            flushJvmDnsCacheSafely()
            refreshSnapshot("Red anterior perdida")
        }

        override fun onUnavailable() {
            refreshSnapshot("Red no disponible")
        }
    }

    init {
        flushJvmDnsCacheSafely()
        registerCallbackIfNeeded()
        refreshSnapshot("Inicializado")
    }

    private fun registerCallbackIfNeeded() {
        val mgr = cm ?: return
        if (callbackRegistered.compareAndSet(false, true)) {
            runCatching {
                mgr.registerDefaultNetworkCallback(defaultCallback)
            }.onFailure {
                callbackRegistered.set(false)
            }
        }
    }

    fun flushJvmDnsCacheSafely() {
        runCatching {
            Security.setProperty("networkaddress.cache.ttl", "0")
            Security.setProperty("networkaddress.cache.negative.ttl", "0")
        }
    }

    fun refreshSnapshot(
        reason: String = "Sincronizado",
        hintNetwork: Network? = null,
        hintCaps: NetworkCapabilities? = null,
        hintLink: LinkProperties? = null
    ) {
        val mgr = cm
        if (mgr == null) {
            _networkEnv.value = LiveNetworkEnvironment(lastEventNote = "ConnectivityManager no disponible")
            return
        }
        val snapshot = runCatching {
            val activeNet = hintNetwork ?: mgr.activeNetwork
            if (activeNet == null) {
                return@runCatching LiveNetworkEnvironment(
                    isConnected = false,
                    transportLabel = "Sin conexión",
                    generationEpoch = _networkEnv.value.generationEpoch + 1L,
                    lastEventNote = reason
                )
            }
            val caps = hintCaps ?: mgr.getNetworkCapabilities(activeNet)
            val lp = hintLink ?: mgr.getLinkProperties(activeNet)

            val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true ||
                (lp?.interfaceName?.startsWith("tun", ignoreCase = true) == true)

            val transport = when {
                caps == null -> "Red activa"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Datos Móviles"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet OTG"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "Túnel VPN"
                else -> "Otro transporte"
            }

            val dnsList = lp?.dnsServers
                ?.mapNotNull { it.hostAddress }
                ?.distinct()
                .orEmpty()

            val privateDnsOn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lp?.isPrivateDnsActive == true
            } else false

            val privateDnsHost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lp?.privateDnsServerName.orEmpty()
            } else ""

            val iface = lp?.interfaceName.orEmpty()
            val downMbps = ((caps?.linkDownstreamBandwidthKbps ?: 0) / 1000).coerceAtLeast(0)
            val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            val internet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val metered = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false

            LiveNetworkEnvironment(
                isConnected = internet || isVpn,
                transportLabel = transport,
                isVpnActive = isVpn,
                isPrivateDnsActive = privateDnsOn,
                privateDnsServer = privateDnsHost,
                dnsServers = dnsList,
                interfaceName = iface,
                linkSpeedMbps = downMbps,
                validated = validated,
                metered = metered,
                generationEpoch = _networkEnv.value.generationEpoch + 1L,
                lastEventNote = reason
            )
        }.getOrElse { err ->
            LiveNetworkEnvironment(
                isConnected = false,
                transportLabel = "Red protegida",
                generationEpoch = _networkEnv.value.generationEpoch + 1L,
                lastEventNote = "Recuperado de evento de red: ${err.javaClass.simpleName}"
            )
        }
        _networkEnv.value = snapshot
    }

    suspend fun resolveHostResilient(host: String, settings: InfinitySettings): Result<List<String>> =
        withContext(Dispatchers.IO) {
            if (settings.isOfflineMode) {
                return@withContext Result.failure(
                    IllegalStateException("Modo Offline de Infinity activo: resolución DNS externa pausada.")
                )
            }
            val cleanHost = host.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore("/")
                .substringBefore(":")
            if (cleanHost.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Host vacío"))
            }
            flushJvmDnsCacheSafely()
            refreshSnapshot("Resolución DNS: $cleanHost")
            runCatching {
                val activeNet = cm?.activeNetwork
                val addresses = if (activeNet != null) {
                    runCatching { activeNet.getAllByName(cleanHost) }.getOrNull()
                        ?: InetAddress.getAllByName(cleanHost)
                } else {
                    InetAddress.getAllByName(cleanHost)
                }
                val ips = addresses.mapNotNull { it.hostAddress }.distinct()
                if (ips.isEmpty()) error("Sin registros A/AAAA para $cleanHost")
                ips
            }
        }

    suspend fun probeTcpLatency(host: String, port: Int = 443, settings: InfinitySettings): Result<Long> =
        withContext(Dispatchers.IO) {
            if (settings.isOfflineMode) {
                return@withContext Result.failure(
                    IllegalStateException("Modo Offline de Infinity activo: prueba de red externa pausada.")
                )
            }
            val resolved = resolveHostResilient(host, settings).getOrElse {
                return@withContext Result.failure(it)
            }
            val targetIp = resolved.first()
            runCatching {
                val startNs = System.nanoTime()
                val activeNet = cm?.activeNetwork
                val socket = if (activeNet != null) {
                    runCatching { activeNet.socketFactory.createSocket() }.getOrElse { Socket() }
                } else {
                    Socket()
                }
                socket.use { s ->
                    s.connect(InetSocketAddress(targetIp, port), 3500)
                }
                ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            }
        }

    suspend fun probeHttpHead(rawUrl: String, settings: InfinitySettings): Result<String> =
        withContext(Dispatchers.IO) {
            if (settings.isOfflineMode) {
                return@withContext Result.failure(
                    IllegalStateException("Modo Offline de Infinity activo: peticiones salientes deshabilitadas.")
                )
            }
            val targetUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
            flushJvmDnsCacheSafely()
            refreshSnapshot("Sonda HTTP")
            runCatching {
                val url = URL(targetUrl)
                val activeNet = cm?.activeNetwork
                val conn = (if (activeNet != null) {
                    runCatching { activeNet.openConnection(url) }.getOrElse { url.openConnection() }
                } else {
                    url.openConnection()
                }) as HttpURLConnection
                conn.instanceFollowRedirects = true
                conn.requestMethod = "HEAD"
                conn.connectTimeout = 4500
                conn.readTimeout = 4500
                try {
                    val code = conn.responseCode
                    val msg = conn.responseMessage.orEmpty()
                    val server = conn.getHeaderField("Server") ?: "N/D"
                    "HTTP $code $msg · Server: $server · Red: ${_networkEnv.value.shortSummary()}"
                } finally {
                    conn.disconnect()
                }
            }
        }

    companion object {
        @Volatile
        private var INSTANCE: InfinityEnvironmentObserver? = null

        fun getInstance(context: Context): InfinityEnvironmentObserver {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: InfinityEnvironmentObserver(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
