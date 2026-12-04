package com.alandaitch.wiflash

import com.alandaitch.wiflash.NetworkMatcher.Nearby
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NetworkMatcherTest {
    private fun find(wanted: String, vararg networks: Pair<String, Int>) =
        NetworkMatcher.find(wanted, networks.map { Nearby(it.first, it.second) })

    @Test
    fun exactNameWins() {
        assertEquals("CasaPerez", find("CasaPerez", "casaperez" to -40, "CasaPerez" to -80))
    }

    @Test
    fun ignoresCase() {
        assertEquals("CasaPerez", find("casaperez", "Vecino" to -50, "CasaPerez" to -70))
        assertEquals("FIBERTEL WIFI 123", find("Fibertel WiFi 123", "FIBERTEL WIFI 123" to -60))
        assertEquals("starbucks_guest", find("STARBUCKS_GUEST", "starbucks_guest" to -60))
    }

    @Test
    fun ignoresSurroundingAndRepeatedSpaces() {
        assertEquals("Casa Perez", find("  casa  perez ", "Casa Perez" to -60))
    }

    @Test
    fun ignoresAccents() {
        assertEquals("Café Martínez", find("cafe martinez", "Café Martínez" to -60))
        assertEquals("Panaderia", find("PANADERÍA", "Panaderia" to -60))
    }

    @Test
    fun ignoresSeparatorsAsLastResort() {
        assertEquals("Casa_Perez", find("casa perez", "Casa_Perez" to -60))
        assertEquals("Casa-Perez-5G", find("CASA PEREZ 5G", "Casa-Perez-5G" to -60))
    }

    @Test
    fun prefersCloserMatchOverLooser() {
        assertEquals("Casa Perez", find("casa perez", "Casa_Perez" to -30, "Casa Perez" to -80))
    }

    @Test
    fun picksStrongestSignalAmongEqualMatches() {
        assertEquals("CASAPEREZ", find("casaperez", "CasaPerez" to -80, "CASAPEREZ" to -45))
    }

    @Test
    fun returnsNullWhenNothingMatches() {
        assertNull(find("CasaPerez", "Vecino" to -40, "CasaPerez5G" to -50))
        assertNull(find("", "Vecino" to -40))
        assertNull(find("Casa", "" to -40))
        assertNull(find("___", "-" to -40))
    }
}
