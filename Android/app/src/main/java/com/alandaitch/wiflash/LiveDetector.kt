package com.alandaitch.wiflash

/**
 * Decide cuándo mostrar o esconder la red detectada en vivo.
 * No usa Android. Por eso se prueba con tests JVM.
 */
class LiveDetector(private val missesToLose: Int = 4) {
    enum class Event { DETECTED, LOST }

    private var last: WiFiCredentials? = null
    private var reported: WiFiCredentials? = null
    private var misses = 0

    /** Exige dos lecturas iguales seguidas. Evita mostrar lecturas a medias. */
    fun update(candidate: WiFiCredentials?): Event? {
        if (candidate == null) {
            last = null
            misses += 1
            if (misses != missesToLose || reported == null) return null
            reported = null
            return Event.LOST
        }
        misses = 0
        val previous = last
        last = candidate
        if (candidate != previous || candidate == reported) return null
        reported = candidate
        return Event.DETECTED
    }

    /** Olvida lo detectado. Sirve al volver a la cámara. */
    fun reset() {
        last = null
        reported = null
        misses = 0
    }
}

/** Deja pasar un cuadro por vez, con una pausa mínima entre lecturas. Cuida la batería. */
class FrameThrottle(private val intervalMillis: Long = 400) {
    private var busy = false
    private var lastRun = Long.MIN_VALUE / 2

    /** Devuelve true si este cuadro se puede leer ahora. */
    fun tryBegin(now: Long): Boolean {
        if (busy || now - lastRun < intervalMillis) return false
        busy = true
        return true
    }

    /** Marca el fin de la lectura. La pausa cuenta desde acá. */
    fun finish(now: Long) {
        busy = false
        lastRun = now
    }
}
