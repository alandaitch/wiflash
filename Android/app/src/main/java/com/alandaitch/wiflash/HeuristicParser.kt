package com.alandaitch.wiflash

/**
 * Interpreta los renglones sin IA. Funciona como respaldo en teléfonos sin Gemini Nano.
 * Copia las reglas de la app iOS: mismas expresiones y mismo modo requireLabel.
 * Suma etiquetas en portugués, francés, alemán e italiano al final de cada lista.
 * Así las etiquetas originales conservan su prioridad. Pasá estas etiquetas también a iOS.
 *
 * Desde la 1.1 también entiende etiquetas con sufijo ("Clave de red:", "Contraseña WiFi:"),
 * etiquetas WPA, el punto como separador y la red y la clave en el mismo renglón sin dos puntos.
 * "Usuario" y "código" son etiquetas débiles: solo se usan si no hay una etiqueta mejor.
 *
 * Desde la 1.2 descarta el tipo de seguridad ("WPA/WPA2/WPA3", "Seguridad: WPA2-Personal", "Abierta").
 * Un renglón que solo tiene palabras de seguridad nunca es el nombre de la red ni la clave.
 * Si el renglón tiene además otro texto, como "WPA Casa", sigue valiendo como nombre.
 */
object HeuristicParser {
    private const val NETWORK_LABEL =
        """(?:nombre de (?:la )?red|red wi-?fi|wi-?fi|wi fi|ssid|red|nombre|network(?: name)?|name""" +
            """|nome da rede|rede|nom du r(?:é|e)seau|r(?:é|e)seau|netzwerkname|netzwerk|wlan|nome della rete|rete)"""

    /** Se confunden con datos de una persona. Solo cuentan si no hay otra etiqueta de red. */
    private const val WEAK_NETWORK_LABEL = """(?:usuario|user)"""

    /** Sufijo opcional tras la etiqueta de red: "Nombre de la red WiFi", "Red WIFI". */
    private const val NETWORK_SUFFIX = """(?:\s+(?:wi-?fi|wi fi|wlan|inal(?:á|a)mbrica))?"""

    private const val PASSWORD_LABEL =
        """(?:contrase(?:ñ|n)a|clave|password|passwd|pass|pwd|psw|pw|wpa2?(?:[\s-]*(?:psk|key))?|key|contra""" +
            """|senha|mot de passe|mdp|passwort|kennwort|wlan-schl(?:ü|ue)ssel|netzwerkschl(?:ü|ue)ssel""" +
            """|schl(?:ü|ue)ssel|chiave)"""

    /** Se confunde con códigos postales o de reserva. Solo cuenta si no hay otra etiqueta de clave. */
    private const val WEAK_PASSWORD_LABEL = """(?:c(?:ó|o)digo)"""

    /** Etiquetas largas. Solo con estas se parte un renglón "Red: Casa Clave casa1234" con un espacio. */
    private const val LONG_PASSWORD_LABEL =
        """(?:contrase(?:ñ|n)a|clave|password|senha|mot de passe|passwort|kennwort|chiave)"""

    /** Sufijo opcional tras la etiqueta de clave: "Clave de red", "Contraseña WiFi", "Clave del WiFi", "Clave WPA". */
    private const val PASSWORD_SUFFIX =
        """(?:\s+(?:del?\s+)?(?:la\s+)?(?:red|wi-?fi|wi fi|wlan|wpa2?|internet|rede|r(?:é|e)seau|rete)""" +
            """(?:\s+(?:wi-?fi|wlan))?)?"""

    /** Prefijo opcional antes de la etiqueta de clave: "WiFi Password", "Network key". */
    private const val PASSWORD_PREFIX = """(?:(?:wi-?fi|wi fi|wlan|network|red|rede|r(?:é|e)seau|rete)\s+)?"""

    /** Separadores. El punto cuenta solo si lo sigue un espacio o el final, como en "Red. Casa". */
    private const val NETWORK_SEPARATOR = """(?:[:=;>]|[-.](?=\s|$))"""
    private const val PASSWORD_SEPARATOR = """(?:[:=;>\-]|\.(?=\s|$))"""

    private fun networkRegex(label: String) =
        regex("""^\s*""" + label + NETWORK_SUFFIX + """\s*(?:""" + NETWORK_SEPARATOR + """\s*(.*))?$""")

    /** Acepta "Clave 1234" sin separador y "PW-1234" con guion pegado. */
    private fun passwordRegex(label: String) =
        regex("""^\s*""" + PASSWORD_PREFIX + label + PASSWORD_SUFFIX + """\b\s*""" + PASSWORD_SEPARATOR + """?\s*(.*)$""")

    /** Etiqueta de red. Exige separador para no cortar nombres como "WiFi-Casa". */
    private val networkLine = networkRegex(NETWORK_LABEL)
    private val weakNetworkLine = networkRegex(WEAK_NETWORK_LABEL)
    private val passwordLine = passwordRegex(PASSWORD_LABEL)
    private val weakPasswordLine = passwordRegex(WEAK_PASSWORD_LABEL)

    private const val ANY_PASSWORD_LABEL = """(?:$PASSWORD_LABEL|$WEAK_PASSWORD_LABEL)$PASSWORD_SUFFIX\b"""

    /**
     * Contraseña escrita en el mismo renglón que la red. Corta antes de la etiqueta si
     * tiene separador, si hay dos espacios antes o, en un renglón "Red: …", si es una etiqueta larga con valor.
     */
    private val inlinePassword = regex(
        """\s(?=$ANY_PASSWORD_LABEL\s*[:=;])|\s{2,}(?=$ANY_PASSWORD_LABEL)""",
    )
    private val networkStart = regex("""^\s*$NETWORK_LABEL$NETWORK_SUFFIX\s*$NETWORK_SEPARATOR\s*\S""")
    private val inlineLongPassword = regex("""\s(?=$LONG_PASSWORD_LABEL$PASSWORD_SUFFIX\b\s*\S)""")

    /** Datos que no son ni red ni clave, como "Código postal 1425". */
    private val ignoredLine = regex(
        """^\s*(?:c(?:ó|o)d(?:igo|\.)\s*postal|c\.\s*p\.|zip(?:\s*code)?|postal\s*code|post\s*code""" +
            """|code\s*postal|postleitzahl|plz|cep|c(?:ó|o)digo\s*postal)\b""",
    )

    /** Saludos que no son el nombre de la red, como "¡Bienvenidos!" o "Welcome to …". */
    private val greetingLine = regex(
        """^\W*(?:bienvenid[oa]s?|welcome|bem-?vind[oa]s?|bienvenue|willkommen|benvenut[oi]|hola|hello)""" +
            """(?:\W*$|\s+(?:a|al|a la|to|à|au|em|ao|na|no|bei|im|in|zu|da)\b.*$)""",
    )

    /**
     * Palabras del tipo de seguridad en los 6 idiomas. "personal" y "enterprise" solo cuentan pegadas a WPA.
     * Todas son palabras fijas: la expresión no puede trabarse con renglones largos.
     */
    private const val SECURITY_WORD =
        """(?:wpa[23]?(?:[\s-]*(?:personal|enterprise|empresa))?|wep|psk|sae|owe|aes|tkip|ccmp|mixed|mixto|transition""" +
            """|open|abierta|aberta|ouvert|offen|aperta|ninguna|ninguno|none|nenhuma|aucune|aucun|keine|nessuna""" +
            """|sin seguridad|no security|(?:tipo|modo) de seguridad|seguridad|security(?:\s+(?:type|mode))?""" +
            """|seguran(?:ç|c)a|s(?:é|e)curit(?:é|e)|sicherheit|sicurezza|encryption|cifrado|encriptaci(?:ó|o)n""" +
            """|criptografia|chiffrement|verschl(?:ü|ue)sselung|crittografia|auth(?:entication)?|autenticaci(?:ó|o)n)"""

    /** Entre palabras de seguridad puede haber barras, espacios, guiones, paréntesis o nada ("WPAWPA2WPA3"). */
    private const val SECURITY_SEPARATOR = """[\s/:=()\[\],;+&|·-]*"""

    private val securityLine = regex("""^$SECURITY_SEPARATOR(?:$SECURITY_WORD$SECURITY_SEPARATOR)+$""")

    /**
     * True si [text] solo dice el tipo de seguridad, como "WPA/WPA2/WPA3", "WPAWPA2WPA3" o "Seguridad: WPA2-PSK".
     * "WPA Casa" o "WPA: casa1234" no cuentan: tienen otro texto además de la seguridad.
     */
    /**
     * "WPA" sin separador seguido de otro texto, como "WPA Casa", es un nombre y no la etiqueta de la clave.
     * "WPA: casa1234", "WPA key casa1234" y "WPA2-PSK casa1234" siguen siendo la clave.
     */
    private val wpaName = regex("""^\s*wpa[23]?\s+(?!(?:psk|key)\b)[^\s:=;>.\-]""")

    internal fun isSecurityLabel(text: String): Boolean =
        text.isNotBlank() && text.length <= 80 && securityLine.matches(text)

    private enum class Kind { NETWORK, PASSWORD }

    /**
     * [skip] marca renglones que no sirven como valor: saludos, códigos postales y tipos de seguridad.
     * [security] marca el tipo de seguridad. Una etiqueta sola no busca su valor más allá de ese renglón.
     */
    private class Entry(
        val kind: Kind?,
        val value: String,
        val weak: Boolean = false,
        val skip: Boolean = false,
        val security: Boolean = false,
        var used: Boolean = false,
    )

    /** Con [requireLabel], descarta textos sin etiquetas como "Red:" o "Clave:". Evita falsas alarmas en vivo. */
    fun parse(lines: List<String>, requireLabel: Boolean = false): WiFiCredentials? {
        val entries = lines.flatMap(::splitInline).map(::classify)
        if (requireLabel && entries.none { it.kind != null }) return null
        var ssid: String? = null
        var password: String? = null

        // Leé primero las etiquetas fuertes y después las débiles ("Usuario", "Código").
        // Si la etiqueta está sola, tomá el renglón siguiente.
        for (weak in listOf(false, true)) {
            for (index in entries.indices) {
                val entry = entries[index]
                val kind = entry.kind ?: continue
                if (entry.weak != weak || entry.used) continue
                val taken = when (kind) {
                    Kind.NETWORK -> ssid != null
                    Kind.PASSWORD -> password != null
                }
                // Una etiqueta débil sobrante no toma valores de otros renglones.
                if (weak && taken) continue
                entry.used = true
                var value = entry.value
                if (value.isEmpty()) {
                    val next = nextValue(entries, index)
                    if (next != null) {
                        entries[next].used = true
                        value = entries[next].value
                    }
                }
                if (value.isEmpty()) continue
                when (kind) {
                    Kind.NETWORK -> if (ssid == null) ssid = value
                    Kind.PASSWORD -> if (password == null) password = value
                }
            }
        }

        // Sin etiquetas: la red suele ir primero y la contraseña después. Saltea saludos y tipos de seguridad.
        // En una pantalla con tipo de seguridad, el nombre de la red va antes de ese renglón.
        val firstSecurity = entries.indexOfFirst { it.security }
        val rest = entries.indices.filter { entries[it].kind == null && !entries[it].used && !entries[it].skip }
            .toMutableList()
        if (ssid == null) {
            rest.firstOrNull { firstSecurity < 0 || it < firstSecurity }?.let {
                ssid = entries[it].value
                rest.remove(it)
            }
        }
        if (password == null) rest.firstOrNull()?.let { password = entries[it].value }

        val network = ssid
        if (network.isNullOrEmpty()) return null
        return WiFiCredentials(ssid = network, password = password ?: "")
    }

    /**
     * Valor de una etiqueta sola: el siguiente renglón sin etiqueta. No pasa del tipo de seguridad.
     * Si en el camino hay otras etiquetas vacías, solo toma el valor si alcanzan los valores para todas.
     * Así "Nombre de red" con el campo vacío no se queda con la clave de "Contraseña" que viene después.
     */
    private fun nextValue(entries: List<Entry>, index: Int): Int? {
        var emptyLabels = 0
        var first: Int? = null
        var values = 0
        for (i in index + 1 until entries.size) {
            val entry = entries[i]
            if (entry.security) break
            if (entry.kind != null) {
                if (first == null && !entry.used && entry.value.isEmpty()) emptyLabels++
                continue
            }
            if (entry.used || entry.skip) continue
            if (first == null) first = i
            values++
        }
        return if (values > emptyLabels) first else null
    }

    private fun splitInline(line: String): List<String> {
        val match = inlinePassword.find(line)
            ?: (if (networkStart.containsMatchIn(line)) inlineLongPassword.find(line) else null)
            ?: return listOf(line)
        return listOf(line.substring(0, match.range.first), line.substring(match.range.last + 1))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private fun classify(line: String): Entry {
        if (ignoredLine.containsMatchIn(line)) return Entry(null, line, skip = true)
        if (isSecurityLabel(line)) return Entry(null, line, skip = true, security = true)
        // "SSID: WPA2" deja la red sin nombre: el valor es el tipo de seguridad.
        value(line, networkLine)?.let { return Entry(Kind.NETWORK, if (isSecurityLabel(it)) "" else it) }
        if (!wpaName.containsMatchIn(line)) value(line, passwordLine)?.let { return Entry(Kind.PASSWORD, it) }
        value(line, weakNetworkLine)?.let { return Entry(Kind.NETWORK, it, weak = true) }
        value(line, weakPasswordLine)?.let { return Entry(Kind.PASSWORD, it, weak = true) }
        return Entry(null, line, skip = greetingLine.matches(line))
    }

    /** Devuelve null si el renglón no tiene la etiqueta. Devuelve "" si la etiqueta está sola. */
    private fun value(line: String, regex: Regex): String? {
        val match = regex.find(line) ?: return null
        return match.groups[1]?.value?.trim() ?: ""
    }

    private fun regex(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)
}
