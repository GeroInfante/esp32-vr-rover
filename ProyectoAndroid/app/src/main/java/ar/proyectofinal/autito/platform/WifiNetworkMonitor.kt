package ar.proyectofinal.autito.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address

/**
 * Estado del Wi-Fi atado. [connected]: hay una red Wi-Fi (cualquiera, con o sin internet).
 * [localIpv4]: IPv4 del teléfono en esa red. [onCarSubnet]: esa IPv4 está en la subred del host del auto.
 */
data class WifiStatus(
    val connected: Boolean = false,
    val localIpv4: String? = null,
    val onCarSubnet: Boolean = false,
)

/**
 * Pide la red Wi-Fi (ConnectivityManager.requestNetwork con TRANSPORT_WIFI y SIN exigir NET_CAPABILITY_INTERNET,
 * porque el AP del auto no tiene internet) y ata el proceso a ella con bindProcessToNetwork: así los sockets nuevos
 * (OkHttp, UDP, HttpURLConnection) no salen por datos móviles. onLost → bindProcessToNetwork(null). requestNetwork
 * además evita que el sistema descarte el Wi-Fi sin internet. [carHost] se usa para calcular onCarSubnet
 * (IPv4 literal vs. LinkAddress + prefijo, sin DNS).
 *
 * Requiere CHANGE_NETWORK_STATE; si falta, degrada a registerNetworkCallback (solo escucha, con ACCESS_NETWORK_STATE).
 * Los callbacks llegan en un hilo de ConnectivityManager: el estado mutable está protegido por [lock] y [carHost]
 * también se invoca desde ese hilo, así que debe ser barato y seguro entre hilos (p. ej. leer un StateFlow).
 */
class WifiNetworkMonitor(context: Context, private val carHost: () -> String) {

    private val connectivityManager: ConnectivityManager? =
        (context.applicationContext ?: context).getSystemService(ConnectivityManager::class.java)

    private val lock = Any()

    // Protegidos por lock.
    private var activeCallback: WifiCallback? = null
    private var trackedNetwork: Network? = null
    private var trackedLinkProperties: LinkProperties? = null

    private val _status = MutableStateFlow(WifiStatus())
    val status: StateFlow<WifiStatus> = _status.asStateFlow()

    private val _boundNetworkHandle = MutableStateFlow<Long?>(null)

    /**
     * networkHandle de la red atada (null si ninguna). Cambia cuando hay que recrear sockets.
     * Si bindProcessToNetwork falla (p. ej. una VPN que no deja salir de ella) queda null aunque haya Wi-Fi.
     */
    val boundNetworkHandle: StateFlow<Long?> = _boundNetworkHandle.asStateFlow()

    /** Idempotente. Si ya estaba iniciado no vuelve a registrar: solo recalcula onCarSubnet con el carHost() actual. */
    fun start() {
        val manager = connectivityManager ?: return
        synchronized(lock) {
            if (activeCallback != null) {
                publishStatusLocked()
                return
            }
            val callback = WifiCallback()
            if (registerCallback(manager, callback)) {
                activeCallback = callback
            }
        }
    }

    /** Idempotente: desregistra el callback, desata el proceso y limpia el estado. */
    fun stop() {
        val manager = connectivityManager ?: return
        synchronized(lock) {
            val callback = activeCallback
            activeCallback = null
            if (callback != null) {
                try {
                    manager.unregisterNetworkCallback(callback)
                } catch (e: IllegalArgumentException) {
                    // El sistema ya lo había desregistrado (p. ej. tras onUnavailable).
                    Log.d(TAG, "El callback de red ya estaba desregistrado", e)
                } catch (e: RuntimeException) {
                    Log.w(TAG, "No se pudo desregistrar el callback de red", e)
                }
            }
            detachLocked(manager)
        }
    }

    /** Se llama con [lock] tomado: los callbacks de este registro esperan hasta que activeCallback quede asignado. */
    private fun registerCallback(manager: ConnectivityManager, callback: WifiCallback): Boolean {
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            manager.requestNetwork(request, callback)
            return true
        } catch (e: SecurityException) {
            // Falta CHANGE_NETWORK_STATE: se escucha el Wi-Fi sin pedirlo (igual se puede atar el proceso).
            Log.w(TAG, "requestNetwork sin permiso; se usa registerNetworkCallback", e)
        } catch (e: RuntimeException) {
            // Incluye TooManyRequestsException.
            Log.e(TAG, "No se pudo pedir la red Wi-Fi", e)
            return false
        }
        return try {
            manager.registerNetworkCallback(request, callback)
            true
        } catch (e: RuntimeException) {
            Log.e(TAG, "No se pudo registrar el callback de red", e)
            false
        }
    }

    private fun handleAvailable(callback: WifiCallback, network: Network) {
        val manager = connectivityManager ?: return
        synchronized(lock) {
            if (activeCallback !== callback) return
            if (network != trackedNetwork) {
                trackedNetwork = network
                trackedLinkProperties = null
            }
            // Primero se ata y después se publica el handle: quien recree sockets al verlo cambiar ya sale por acá.
            val bound = ProcessNetworkBinding.bind(manager, this, network)
            _boundNetworkHandle.value = if (bound) network.networkHandle else null
            publishStatusLocked()
        }
    }

    private fun handleLinkProperties(callback: WifiCallback, network: Network, linkProperties: LinkProperties) {
        synchronized(lock) {
            if (activeCallback !== callback || network != trackedNetwork) return
            trackedLinkProperties = linkProperties
            publishStatusLocked()
        }
    }

    private fun handleLost(callback: WifiCallback, network: Network) {
        val manager = connectivityManager ?: return
        synchronized(lock) {
            // Solo importa la red atada: otra red perdida (o un callback viejo) no cambia nada.
            if (activeCallback !== callback || network != trackedNetwork) return
            detachLocked(manager)
        }
    }

    private fun handleUnavailable(callback: WifiCallback) {
        val manager = connectivityManager ?: return
        synchronized(lock) {
            if (activeCallback !== callback) return
            // El sistema ya liberó el pedido: se olvida el callback para que start() pueda pedir la red de nuevo.
            activeCallback = null
            detachLocked(manager)
        }
    }

    private fun detachLocked(manager: ConnectivityManager) {
        if (trackedNetwork != null) {
            ProcessNetworkBinding.release(manager, this)
        }
        trackedNetwork = null
        trackedLinkProperties = null
        _boundNetworkHandle.value = null
        _status.value = WifiStatus()
    }

    private fun publishStatusLocked() {
        if (trackedNetwork == null) {
            _status.value = WifiStatus()
            return
        }
        val ipv4Links = trackedLinkProperties?.linkAddresses.orEmpty().filter { it.address is Inet4Address }
        val carAddress = parseIpv4Literal(currentCarHost())
        val carLink = if (carAddress == null) null else ipv4Links.firstOrNull { it.containsIpv4(carAddress) }
        val shownLink = carLink ?: ipv4Links.firstOrNull()
        _status.value = WifiStatus(
            connected = true,
            localIpv4 = shownLink?.address?.hostAddress,
            onCarSubnet = carLink != null,
        )
    }

    private fun currentCarHost(): String =
        try {
            carHost()
        } catch (e: RuntimeException) {
            // Una excepción en el hilo de ConnectivityManager tiraría abajo la app entera.
            Log.w(TAG, "carHost() falló", e)
            ""
        }

    /** Un objeto nuevo por registro: los callbacks de un registro anterior se reconocen por identidad y se ignoran. */
    private inner class WifiCallback : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            handleAvailable(this, network)
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
            handleLinkProperties(this, network, linkProperties)
        }

        override fun onLost(network: Network) {
            handleLost(this, network)
        }

        override fun onUnavailable() {
            handleUnavailable(this)
        }
    }
}

private const val TAG = "WifiNetworkMonitor"

/**
 * bindProcessToNetwork es global al proceso. Si conviven dos monitores (p. ej. una Activity que termina mientras
 * arranca otra) el que se detiene no debe desatar la red que usa el otro: queda atado el pedido vigente más reciente.
 * Orden de locks: WifiNetworkMonitor.lock → este objeto (nunca al revés).
 */
private object ProcessNetworkBinding {
    private val requests = LinkedHashMap<Any, Network>()

    /** true si el proceso quedó atado a [network]. */
    @Synchronized
    fun bind(manager: ConnectivityManager, owner: Any, network: Network): Boolean {
        requests.remove(owner)
        requests[owner] = network
        return applyLatest(manager)
    }

    @Synchronized
    fun release(manager: ConnectivityManager, owner: Any) {
        if (requests.remove(owner) != null) {
            applyLatest(manager)
        }
    }

    private fun applyLatest(manager: ConnectivityManager): Boolean {
        val target = requests.values.lastOrNull()
        return try {
            manager.bindProcessToNetwork(target)
        } catch (e: RuntimeException) {
            Log.w(TAG, "bindProcessToNetwork($target) falló", e)
            false
        }
    }
}

/** IPv4 "a.b.c.d" decimal sin ceros a la izquierda (como inet_pton), sin consultar DNS. null si no es IPv4 literal. */
private fun parseIpv4Literal(host: String): ByteArray? {
    val parts = host.trim().split('.')
    if (parts.size != 4) return null
    val bytes = ByteArray(4)
    parts.forEachIndexed { index, part ->
        if (part.isEmpty() || part.length > 3 || !part.all { it in '0'..'9' }) return null
        if (part.length > 1 && part[0] == '0') return null
        val value = part.toInt()
        if (value > 255) return null
        bytes[index] = value.toByte()
    }
    return bytes
}

/** true si [ipv4] (4 bytes) cae en la misma subred que esta dirección según su prefixLength. */
private fun LinkAddress.containsIpv4(ipv4: ByteArray): Boolean {
    val own = address.address
    val prefix = prefixLength
    if (own.size != 4 || ipv4.size != 4 || prefix !in 0..32) return false
    val mask = if (prefix == 0) 0 else -1 shl (32 - prefix)
    return (own.toIpv4Int() and mask) == (ipv4.toIpv4Int() and mask)
}

private fun ByteArray.toIpv4Int(): Int = fold(0) { acc, byte -> (acc shl 8) or (byte.toInt() and 0xFF) }
