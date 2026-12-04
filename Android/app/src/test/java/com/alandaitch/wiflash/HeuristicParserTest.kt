package com.alandaitch.wiflash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Casos del parser por reglas. Los siete primeros vienen de la app iOS. */
class HeuristicParserTest {
    private fun parse(vararg lines: String, requireLabel: Boolean = false) =
        HeuristicParser.parse(lines.toList(), requireLabel)

    private fun assertParsed(ssid: String, password: String, vararg lines: String) {
        assertEquals(WiFiCredentials(ssid, password), parse(*lines))
    }

    @Test
    fun labelsOnSeparateLines() {
        assertParsed("CasaPerez", "mate2024!", "WiFi: CasaPerez", "Clave: mate2024!")
    }

    @Test
    fun networkNameWithSpacesAndDigits() {
        assertParsed(
            "Fibertel WiFi652 2.4GHz", "0043521789",
            "Red: Fibertel WiFi652 2.4GHz", "Contraseña: 0043521789",
        )
    }

    @Test
    fun noLabelsUsesOrder() {
        assertParsed("Bar La Esquina", "laesquina123", "Bar La Esquina", "laesquina123")
    }

    @Test
    fun noLabelsWithRequireLabelReturnsNull() {
        assertNull(parse("Bar La Esquina", "laesquina123", requireLabel = true))
    }

    @Test
    fun labelAloneTakesNextLineAndSkipsGreeting() {
        assertParsed("Depto_4B", "Gato.Negro#7", "Bienvenidos!", "Wifi", "Depto_4B", "pass: Gato.Negro#7")
    }

    @Test
    fun passwordLabelAtEndOfNetworkLine() {
        assertParsed("Oficina 5G", "oficina2026", "Red: Oficina 5G Clave:", "oficina2026")
    }

    @Test
    fun dashSeparators() {
        assertParsed("Starbucks_Guest", "cafeconleche", "SSID - Starbucks_Guest", "PW-cafeconleche")
    }

    @Test
    fun dashInsideNetworkNameIsNotALabel() {
        assertParsed("WiFi-Casa", "abc12345", "WiFi-Casa", "abc12345")
    }

    @Test
    fun requireLabelKeepsLabeledText() {
        assertEquals(
            WiFiCredentials("CasaPerez", "mate2024!"),
            parse("WiFi: CasaPerez", "Clave: mate2024!", requireLabel = true),
        )
    }

    @Test
    fun networkWithoutPassword() {
        assertParsed("Biblioteca", "", "Red: Biblioteca")
    }

    @Test
    fun emptyInputReturnsNull() {
        assertNull(parse())
        assertNull(parse("Clave: 12345678"))
    }

    @Test
    fun labelsAreCaseInsensitive() {
        assertParsed("Casa", "secreto99", "RED: Casa", "CONTRASEÑA: secreto99")
    }

    @Test
    fun englishLabels() {
        assertParsed("Rosewood_Guest", "maple-leaf42", "Welcome!", "Wi-Fi: Rosewood_Guest", "Password: maple-leaf42")
    }

    @Test
    fun portugueseLabels() {
        assertParsed("CasaDaPraia", "sol&mar2024", "Rede: CasaDaPraia", "Senha: sol&mar2024")
    }

    @Test
    fun frenchLabelsWithSpaceBeforeColon() {
        assertParsed("Chez_Martin", "croissant75", "Réseau : Chez_Martin", "Mot de passe : croissant75")
    }

    @Test
    fun germanLabels() {
        assertParsed("Familie_Huber", "Brezel2024", "WLAN: Familie_Huber", "Passwort: Brezel2024")
        assertParsed("FRITZ!Box 7590", "1234567890", "Netzwerk: FRITZ!Box 7590", "WLAN-Schlüssel: 1234567890")
    }

    @Test
    fun italianLabels() {
        assertParsed("Casa_Rossi", "pizza4stagioni", "Rete: Casa_Rossi", "Chiave: pizza4stagioni")
    }

    @Test
    fun newLabelsWorkInLiveMode() {
        assertEquals(
            WiFiCredentials("CasaDaPraia", "sol&mar2024"),
            parse("Rede: CasaDaPraia", "Senha: sol&mar2024", requireLabel = true),
        )
    }

    // Casos nuevos de la 1.1: etiquetas con sufijo, WPA, punto como separador y renglones mezclados.

    @Test
    fun passwordLabelWithNetworkSuffix() {
        assertParsed("Casa", "casa1234", "Red: Casa", "Clave de red: casa1234")
        assertParsed("Casa", "casa1234", "Red: Casa", "Clave de la red: casa1234")
    }

    @Test
    fun passwordLabelWithWifiSuffix() {
        assertParsed("Casa", "casa1234", "Red: Casa", "Contraseña WiFi: casa1234")
    }

    @Test
    fun passwordLabelWithDelWifiSuffix() {
        assertParsed("Casa", "x", "Red: Casa", "Clave del WiFi: x")
    }

    @Test
    fun wpaLabels() {
        assertParsed("Casa", "casa1234", "SSID: Casa", "WPA: casa1234")
        assertParsed("Casa", "casa1234", "SSID: Casa", "WPA2: casa1234")
        assertParsed("Casa", "casa1234", "SSID: Casa", "WPA key: casa1234")
        assertParsed("Casa", "casa1234", "SSID: Casa", "Clave WPA: casa1234")
    }

    @Test
    fun wpaLabelWorksInLiveMode() {
        assertEquals(WiFiCredentials("Casa", "casa1234"), parse("SSID: Casa", "WPA: casa1234", requireLabel = true))
    }

    @Test
    fun networkNameLabelWithWifiSuffix() {
        assertParsed("Casa", "casa1234", "Nombre de la red WiFi: Casa", "Contraseña: casa1234")
    }

    @Test
    fun labelsAloneWithSuffixTakeNextLine() {
        assertParsed("Casa", "casa1234", "Contraseña WIFI", "casa1234", "Red WIFI", "Casa")
    }

    @Test
    fun networkAndPasswordOnOneLineWithoutColon() {
        assertParsed("Casa", "casa1234", "Red: Casa  Clave casa1234")
        assertParsed("Casa", "casa1234", "Red: Casa Clave casa1234")
    }

    @Test
    fun dotSeparator() {
        assertParsed("Casa", "x", "Red. Casa", "Clave. x")
    }

    @Test
    fun postalCodeIsNotAPassword() {
        assertParsed("Casa", "", "Red: Casa", "Codigo postal 1425")
        assertParsed("Casa", "", "Red: Casa", "Código postal 1425")
        assertParsed("Casa", "casa1234", "Red: Casa", "Codigo postal 1425", "Clave: casa1234")
    }

    @Test
    fun codeLabelOnlyWhenNoBetterLabel() {
        assertParsed("Casa", "casa1234", "Red: Casa", "Código: 4455", "Clave: casa1234")
        assertParsed("Casa", "casa1234", "Red: Casa", "Código: casa1234")
    }

    @Test
    fun userLabelOnlyWhenNoBetterLabel() {
        assertParsed("Casa", "casa1234", "Usuario: admin", "Red: Casa", "Clave: casa1234")
        assertParsed("Casa", "casa1234", "Usuario: Casa", "Clave: casa1234")
    }

    @Test
    fun greetingIsSkippedWithoutLabels() {
        assertParsed("Casa", "casa1234", "Bienvenidos", "Casa", "casa1234")
        assertParsed("Casa", "casa1234", "¡Bienvenidos!", "Casa", "casa1234")
        assertParsed("Casa", "casa1234", "Welcome to our home", "Casa", "casa1234")
    }

    @Test
    fun passwordLabelWithNetworkPrefix() {
        assertParsed("Casa", "casa1234", "Network: Casa", "Network key: casa1234")
        assertParsed("Casa", "casa1234", "SSID: Casa", "WiFi Password: casa1234")
    }

    @Test
    fun suffixDoesNotEatPasswordsThatStartWithWifi() {
        assertParsed("Casa", "wifi2024", "Red: Casa", "Clave wifi2024")
        assertParsed("Casa", "red12345", "Red: Casa", "Clave red12345")
    }

    // Casos nuevos de la 1.2: el tipo de seguridad nunca es el nombre de la red (reporte de José, 1.1).

    @Test
    fun josesCaseSecurityDropdownIsNotTheNetwork() {
        // Pantalla de José: el desplegable "WPA/WPA2/WPA3" quedaba como nombre de la red.
        // Sin nombre de red legible, no hay red: la app avisa en vez de intentar una red que no existe.
        assertNull(parse("WPAWPA2WPA3", "Chamas5745"))
        assertNull(parse("WPA/WPA2/WPA3", "Chamas5745"))
        assertNull(parse("WPAWPA2WPA3", "Password", "Chamas5745"))
        assertNull(parse("Security", "WPA/WPA2/WPA3", "Password", "Chamas5745"))
    }

    @Test
    fun josesCaseEmptyNetworkNameField() {
        // "Network name" o "SSID" con el campo vacío: no se queda con el tipo de seguridad ni con la clave.
        assertNull(parse("Network name", "WPA/WPA2/WPA3", "Password", "Chamas5745"))
        assertNull(parse("SSID", "Security", "WPAWPA2WPA3", "Password", "Chamas5745"))
        assertNull(parse("Network name", "Password", "Chamas5745"))
        assertNull(parse("SSID: WPA/WPA2/WPA3", "Password: Chamas5745"))
    }

    @Test
    fun josesCaseWithNetworkName() {
        assertParsed(
            "Chamas", "Chamas5745",
            "Network name", "Chamas", "Security", "WPA/WPA2/WPA3", "Password", "Chamas5745",
        )
        assertParsed("Chamas", "Chamas5745", "SSID", "Chamas", "WPAWPA2WPA3", "Password", "Chamas5745")
        assertParsed("Chamas", "Chamas5745", "Chamas", "WPA/WPA2/WPA3", "Chamas5745")
        assertParsed("Chamas", "Chamas5745", "Chamas", "WPAWPA2WPA3", "Password", "Chamas5745")
    }

    @Test
    fun securityLineWithLabelIsSkipped() {
        assertParsed("Casa", "casa1234", "Red: Casa", "Seguridad: WPA2-Personal", "Clave: casa1234")
        assertParsed("Casa", "casa1234", "Seguridad: WPA2", "Red: Casa", "Clave: casa1234")
        assertParsed("Casa", "casa1234", "SSID: Casa", "Security: WPA2-PSK", "Password: casa1234")
        assertParsed("Casa", "casa1234", "Tipo de seguridad", "WPA2/WPA3 Personal", "Red: Casa", "Clave: casa1234")
        assertParsed("Casa", "casa1234", "Network: Casa", "Encryption: AES", "Network key: casa1234")
        assertParsed("Casa", "casa1234", "SSID: Casa", "Security type: WPA/WPA2 (mixed)", "Password: casa1234")
    }

    @Test
    fun securityLineBeforePasswordIsNotThePassword() {
        // Antes, "WPA/WPA2/WPA3" contaba como etiqueta de clave con valor "/WPA2/WPA3".
        assertParsed("Casa", "casa1234", "SSID: Casa", "WPA/WPA2/WPA3", "Password: casa1234")
        assertParsed("Casa", "casa1234", "SSID: Casa", "WPA2-PSK", "casa1234")
        assertParsed("Casa", "casa1234", "SSID: Casa", "WPA2-Personal", "Clave: casa1234")
    }

    @Test
    fun openNetworkWordsAreNotTheNetwork() {
        assertParsed("Biblioteca", "", "Red: Biblioteca", "Seguridad: Abierta")
        assertParsed("Biblioteca", "", "Seguridad: Ninguna", "Red: Biblioteca")
        assertParsed("Biblioteca", "", "Open", "Red: Biblioteca")
        assertParsed("Biblioteca", "", "Biblioteca", "None")
    }

    @Test
    fun networkNamesThatStartWithWpaStillWork() {
        // Regla: si el renglón tiene otro texto además de la seguridad, es un nombre válido.
        assertParsed("WPA Casa", "casa1234", "Red: WPA Casa", "Clave: casa1234")
        assertParsed("WPA Casa", "casa1234", "WPA Casa", "casa1234")
        assertParsed("WPA2_Oficina", "x1234567", "SSID: WPA2_Oficina", "Password: x1234567")
        assertParsed("WPA3 Depto", "casa1234", "WPA3 Depto", "Clave: casa1234")
    }

    @Test
    fun wpaPasswordLabelsStillWork() {
        assertParsed("Casa", "casa1234", "SSID: Casa", "WPA2: casa1234")
        assertParsed("Casa", "casa1234", "SSID: Casa", "WPA2-PSK: casa1234")
        assertParsed("Casa", "casa1234", "SSID: Casa", "WPA key", "casa1234")
    }

    @Test
    fun stackedLabelsStillTakeTheirValues() {
        // Etiquetas arriba y valores abajo: alcanzan los valores para las dos.
        assertParsed("Casa", "casa1234", "Red", "Clave", "Casa", "casa1234")
        assertParsed("Casa", "", "Red", "Casa", "Clave")
    }

    @Test
    fun securityLabelDetection() {
        listOf(
            "WPA", "WPA2", "WPA3", "WPA/WPA2", "WPA2/WPA3", "WPA/WPA2/WPA3", "WPAWPA2WPA3", "WPA2WPA3",
            "WPA / WPA2 / WPA3", "WPA-PSK", "WPA2-PSK", "WPA2 PSK", "WPA2-Personal", "WPA3-SAE", "WEP",
            "Open", "Abierta", "Ninguna", "None", "Seguridad", "Security", "Encryption", "Cifrado",
            "Tipo de seguridad", "Seguridad: WPA2", "Security: WPA2-PSK (AES)", "Segurança: WPA2",
            "Sécurité : WPA2", "Sicherheit: WPA2", "Sicurezza: WPA2", "WPA2-Enterprise", "WPA2/WPA3 Personal",
        ).forEach { assertTrue(it, HeuristicParser.isSecurityLabel(it)) }
        listOf(
            "WPA Casa", "Casa WPA2", "WPA: casa1234", "WPA2_Oficina", "Chamas5745", "Fibertel WiFi652",
            "Openspace", "", " ",
        ).forEach { assertFalse(it, HeuristicParser.isSecurityLabel(it)) }
    }
}
