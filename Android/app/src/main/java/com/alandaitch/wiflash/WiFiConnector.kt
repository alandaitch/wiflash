package com.alandaitch.wiflash

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.alandaitch.wiflash.ui.NoticeAction
import java.net.Inet4Address
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Une el teléfono a una red WiFi con el diálogo del sistema (Android 11+).
 * El diálogo guarda la red y la conecta. No usa WifiNetworkSpecifier: esa vía crea una red sin internet.
 */
class WiFiConnector(context: Context) {
    enum class Failure(@param:StringRes val message: Int, val action: NoticeAction? = null) {
        CANCELLED(R.string.error_cancelled),
        INVALID_PASSWORD(R.string.error_password_length),
        INVALID_CHARACTERS(R.string.error_password_characters),
        INVALID_NETWORK(R.string.error_network_name),
        WIFI_OFF(R.string.error_wifi_off, NoticeAction.OPEN_WIFI_SETTINGS),
        NOT_SAVED(R.string.error_not_saved),
        NOT_JOINED(R.string.error_not_joined),
        SAVED_NOT_JOINED(R.string.error_saved_not_joined, NoticeAction.OPEN_WIFI_SETTINGS),
        UNSUPPORTED(R.string.error_unsupported),
    }

    class Error(val failure: Failure) : Exception(failure.name)

    private val app = context.applicationContext
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
    private val connectivity = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    /** Abre el diálogo del sistema. La Activity lo registra al crearse y lo borra al destruirse. */
    var launcher: ActivityResultLauncher<Intent>? = null
    private var pending: CompletableDeferred<ActivityResult>? = null

    /** Recibe la respuesta del diálogo. */
    fun deliver(result: ActivityResult) {
        pending?.complete(result)
    }

    /** Pide el permiso para ver las redes cercanas. La Activity lo registra al crearse. */
    var permissionLauncher: ActivityResultLauncher<Array<String>>? = null
    private var pendingPermission: CompletableDeferred<Boolean>? = null

    /** Lo pide una sola vez por sesión. Si el usuario dice que no, la app usa el nombre tal cual. */
    private var permissionAsked = false

    /** Recibe la respuesta del permiso para ver las redes cercanas. */
    fun deliverPermission(result: Map<String, Boolean>) {
        pendingPermission?.complete(result[Manifest.permission.ACCESS_FINE_LOCATION] == true)
    }

    /**
     * Conecta y verifica. Devuelve el nombre real de la red.
     * Lanza [Error] con un mensaje claro si falla.
     */
    suspend fun connect(ssid: String, password: String): String {
        suggestion(ssid, password)
        if (wifi?.isWifiEnabled == false) throw Error(Failure.WIFI_OFF)
        val network = nearbyName(ssid) ?: ssid
        val suggestion = suggestion(network, password)
        val open = password.isEmpty()
        val launcher = launcher ?: throw Error(Failure.UNSUPPORTED)

        val watcher = WifiWatcher(connectivity)
        watcher.start()
        try {
            // Esperá los avisos de las redes actuales. Así se distingue la red nueva.
            delay(500)
            val before = watcher.networks()

            val result = CompletableDeferred<ActivityResult>().also { pending = it }
            val intent = Intent(Settings.ACTION_WIFI_ADD_NETWORKS)
                .putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(suggestion))
            try {
                launcher.launch(intent)
            } catch (_: ActivityNotFoundException) {
                throw Error(Failure.UNSUPPORTED)
            }
            val answer = result.await()
            if (answer.resultCode != Activity.RESULT_OK) throw Error(Failure.CANCELLED)
            val code = answer.data
                ?.getIntegerArrayListExtra(Settings.EXTRA_WIFI_NETWORK_RESULT_LIST)
                ?.firstOrNull()
                ?: Settings.ADD_WIFI_RESULT_SUCCESS

            when (code) {
                Settings.ADD_WIFI_RESULT_ADD_OR_UPDATE_FAILED -> throw Error(Failure.NOT_SAVED)
                Settings.ADD_WIFI_RESULT_ALREADY_EXISTS -> {
                    // El sistema no conecta una red que ya estaba guardada. Suele estar conectada.
                    // Sin ubicación no se ve el nombre. Se acepta una red WiFi con la misma seguridad.
                    if (watcher.networks().values.any { it.fingerprint != null && it.matches(open) }) return network
                    watcher.awaitNew(before, open, ALREADY_SAVED_TIMEOUT) ?: throw Error(Failure.SAVED_NOT_JOINED)
                }
                else -> watcher.awaitNew(before, open, JOIN_TIMEOUT) ?: throw Error(Failure.NOT_JOINED)
            }
            return network
        } finally {
            pending = null
            watcher.stop()
        }
    }

    /**
     * Busca la red entre las cercanas aunque el nombre tenga otras mayúsculas, acentos o espacios.
     * Android conecta solo con el nombre exacto, así que devuelve el nombre real de la red.
     * Android solo muestra las redes cercanas con el permiso de ubicación precisa.
     * Sin permiso devuelve null y la app usa el nombre tal como está escrito.
     * La lista no se guarda ni sale del teléfono.
     */
    private suspend fun nearbyName(ssid: String): String? {
        val manager = wifi ?: return null
        if (!canScan()) return null
        val cached = NetworkMatcher.find(ssid, nearby(manager))
        if (cached != null) return cached
        // La lista guardada puede ser vieja. Pedí un escaneo nuevo y esperalo un momento.
        freshScan(manager)
        return NetworkMatcher.find(ssid, nearby(manager))
    }

    /** Hay permiso para ver las redes cercanas. Si falta, lo pide una vez por sesión. */
    private suspend fun canScan(): Boolean {
        val fine = Manifest.permission.ACCESS_FINE_LOCATION
        if (ContextCompat.checkSelfPermission(app, fine) == PackageManager.PERMISSION_GRANTED) return true
        if (permissionAsked) return false
        val request = permissionLauncher ?: return false
        permissionAsked = true
        val answer = CompletableDeferred<Boolean>().also { pendingPermission = it }
        return try {
            // Android 12+ exige pedir la aproximada junto con la precisa.
            request.launch(arrayOf(fine, Manifest.permission.ACCESS_COARSE_LOCATION))
            answer.await()
        } catch (_: Exception) {
            false
        } finally {
            pendingPermission = null
        }
    }

    @Suppress("DEPRECATION", "MissingPermission")
    private fun nearby(manager: WifiManager): List<NetworkMatcher.Nearby> = try {
        manager.scanResults.orEmpty().map { NetworkMatcher.Nearby(it.SSID.orEmpty(), it.level) }
    } catch (_: SecurityException) {
        emptyList()
    }

    @Suppress("DEPRECATION", "MissingPermission")
    private suspend fun freshScan(manager: WifiManager) {
        val done = CompletableDeferred<Unit>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                done.complete(Unit)
            }
        }
        try {
            ContextCompat.registerReceiver(
                app,
                receiver,
                IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        } catch (_: Exception) {
            return
        }
        try {
            val started = runCatching { manager.startScan() }.getOrDefault(false)
            if (started) withTimeoutOrNull(SCAN_TIMEOUT) { done.await() }
        } finally {
            runCatching { app.unregisterReceiver(receiver) }
        }
    }

    /** Valida los datos antes de abrir el diálogo. WPA2 exige ASCII y de 8 a 63 caracteres. */
    private fun suggestion(ssid: String, password: String): WifiNetworkSuggestion {
        if (ssid.toByteArray(Charsets.UTF_8).size > MAX_SSID_BYTES) throw Error(Failure.INVALID_NETWORK)
        if (password.isNotEmpty()) {
            if (password.any { it.code !in 0x20..0x7E }) throw Error(Failure.INVALID_CHARACTERS)
            val hexKey = password.length == 64 && password.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
            if (password.length !in 8..63 && !hexKey) throw Error(Failure.INVALID_PASSWORD)
        }
        return try {
            WifiNetworkSuggestion.Builder()
                .setSsid(ssid)
                .apply { if (password.isNotEmpty()) setWpa2Passphrase(password) }
                .build()
        } catch (_: IllegalArgumentException) {
            throw Error(if (password.isEmpty()) Failure.INVALID_NETWORK else Failure.INVALID_PASSWORD)
        }
    }

    /** Datos que identifican una conexión sin conocer su nombre. */
    private data class Fingerprint(val addresses: Set<String>, val gateways: Set<String>)

    /** Estado de una red WiFi visto por el callback. */
    private data class Seen(val fingerprint: Fingerprint? = null, val security: Int? = null) {
        /** Android 12+ informa el tipo de seguridad. Una red abierta no es la red con contraseña. */
        fun matches(open: Boolean): Boolean {
            val type = security ?: return true
            val openTypes = setOf(WifiInfo.SECURITY_TYPE_OPEN, WifiInfo.SECURITY_TYPE_OWE)
            return if (open) type in openTypes else type !in openTypes
        }
    }

    /**
     * Sigue las redes WiFi con internet. No pide ubicación.
     * Sin ubicación, Android oculta el nombre de la red. Por eso compara contra las redes previas.
     * Si falla la red nueva, Android vuelve a la anterior con otro identificador.
     * Por eso también compara las direcciones IPv4 y el gateway de cada red.
     */
    private class WifiWatcher(private val connectivity: ConnectivityManager?) {
        private val current = MutableStateFlow<Map<Network, Seen>>(emptyMap())
        private val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = current.update { it + (network to (it[network] ?: Seen())) }

            override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) = current.update {
                it + (network to (it[network] ?: Seen()).copy(fingerprint = fingerprint(properties)))
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = current.update {
                it + (network to (it[network] ?: Seen()).copy(security = security(capabilities)))
            }

            override fun onLost(network: Network) = current.update { it - network }
        }

        fun start() {
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            runCatching { connectivity?.registerNetworkCallback(request, callback) }
        }

        fun stop() {
            runCatching { connectivity?.unregisterNetworkCallback(callback) }
        }

        fun networks(): Map<Network, Seen> = current.value

        /** Espera una red WiFi distinta de las que había antes del diálogo. */
        suspend fun awaitNew(before: Map<Network, Seen>, open: Boolean, timeoutMillis: Long): Network? =
            withTimeoutOrNull(timeoutMillis) {
                current.first { now -> now.any { (network, seen) -> isNew(network, seen, before, open) } }
                    .entries.first { (network, seen) -> isNew(network, seen, before, open) }.key
            }

        private fun isNew(network: Network, seen: Seen, before: Map<Network, Seen>, open: Boolean): Boolean {
            if (network in before) return false
            val fingerprint = seen.fingerprint ?: return false
            // La misma IP y el mismo gateway indican que volvió la red anterior.
            if (before.values.any { it.fingerprint == fingerprint }) return false
            return seen.matches(open)
        }

        private fun fingerprint(properties: LinkProperties): Fingerprint? {
            val addresses = properties.linkAddresses
                .map { it.address }
                .filterIsInstance<Inet4Address>()
                .mapNotNull { it.hostAddress }
                .toSet()
            if (addresses.isEmpty()) return null
            val gateways = properties.routes
                .filter { it.isDefaultRoute && it.hasGateway() }
                .mapNotNull { it.gateway?.hostAddress }
                .toSet()
            return Fingerprint(addresses, gateways)
        }

        private fun security(capabilities: NetworkCapabilities): Int? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
            val info = capabilities.transportInfo as? WifiInfo ?: return null
            return info.currentSecurityType.takeIf { it != WifiInfo.SECURITY_TYPE_UNKNOWN }
        }
    }

    private companion object {
        const val MAX_SSID_BYTES = 32
        const val JOIN_TIMEOUT = 20_000L
        const val ALREADY_SAVED_TIMEOUT = 8_000L
        const val SCAN_TIMEOUT = 4_000L
    }
}
