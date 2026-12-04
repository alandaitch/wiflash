import Foundation

/// Interpreta los renglones sin IA. Funciona como respaldo en iPhones sin Apple Intelligence.
enum HeuristicParser {
    // Las etiquetas en portugués, francés, alemán e italiano van al final. Así conservan la prioridad original.
    private static let networkLabel = #"(?:nombre de (?:la )?red|red wi-?fi|wi-?fi|wi fi|ssid|red|nombre|network|usuario|user|name"#
        + #"|nome da rede|rede|nom du r(?:é|e)seau|r(?:é|e)seau|netzwerkname|netzwerk|wlan|nome della rete|rete)"#
    private static let passwordLabel = #"(?:contrase(?:ñ|n)a|clave|password|passwd|pass|pwd|psw|pw|key|contra|c(?:ó|o)digo"#
        + #"|senha|mot de passe|mdp|passwort|kennwort|wlan-schl(?:ü|ue)ssel|netzwerkschl(?:ü|ue)ssel|schl(?:ü|ue)ssel|chiave)"#

    /// Etiqueta de red. Exige separador para no cortar nombres como "WiFi-Casa".
    private static let networkLine = regex(#"^\s*"# + networkLabel + #"\s*(?:(?:[:=;>]|-(?=\s))\s*(.*))?$"#)
    /// Etiqueta de contraseña. Acepta "Clave 1234" sin separador y "PW-1234" con guion pegado.
    private static let passwordLine = regex(#"^\s*"# + passwordLabel + #"\b\s*[:=;>\-]?\s*(.*)$"#)
    /// Contraseña escrita en el mismo renglón que la red.
    private static let inlinePassword = regex(#"\s(?="# + passwordLabel + #"\b\s*[:=;])"#)

    private enum Kind { case network, password }

    private struct Entry {
        let kind: Kind?
        let value: String
        var used = false
    }

    /// Con `requireLabel`, descarta textos sin etiquetas como "Red:" o "Clave:". Evita falsas alarmas en vivo.
    static func parse(_ lines: [String], requireLabel: Bool = false) -> WiFiCredentials? {
        var entries = lines.flatMap(splitInline).map(classify)
        if requireLabel, !entries.contains(where: { $0.kind != nil }) { return nil }
        var ssid: String?
        var password: String?

        // Leé los renglones con etiqueta. Si la etiqueta está sola, tomá el renglón siguiente.
        for index in entries.indices {
            guard let kind = entries[index].kind else { continue }
            entries[index].used = true
            var value = entries[index].value
            if value.isEmpty,
               let next = entries.indices.first(where: { $0 > index && entries[$0].kind == nil && !entries[$0].used }) {
                entries[next].used = true
                value = entries[next].value
            }
            guard !value.isEmpty else { continue }
            switch kind {
            case .network where ssid == nil: ssid = value
            case .password where password == nil: password = value
            default: break
            }
        }

        // Sin etiquetas: la red suele ir primero y la contraseña después.
        var rest = entries.filter { $0.kind == nil && !$0.used }.map(\.value).makeIterator()
        if ssid == nil { ssid = rest.next() }
        if password == nil { password = rest.next() }

        guard let ssid, !ssid.isEmpty else { return nil }
        return WiFiCredentials(ssid: ssid, password: password ?? "")
    }

    private static func splitInline(_ line: String) -> [String] {
        let range = NSRange(line.startIndex..., in: line)
        guard let match = inlinePassword.firstMatch(in: line, range: range),
              let cut = Range(match.range, in: line) else { return [line] }
        return [String(line[..<cut.lowerBound]), String(line[cut.upperBound...])]
            .map { $0.trimmingCharacters(in: .whitespaces) }
    }

    private static func classify(_ line: String) -> Entry {
        if let value = value(in: line, matching: networkLine) { return Entry(kind: .network, value: value) }
        if let value = value(in: line, matching: passwordLine) { return Entry(kind: .password, value: value) }
        return Entry(kind: nil, value: line)
    }

    /// Devuelve nil si el renglón no tiene la etiqueta. Devuelve "" si la etiqueta está sola.
    private static func value(in line: String, matching regex: NSRegularExpression) -> String? {
        let range = NSRange(line.startIndex..., in: line)
        guard let match = regex.firstMatch(in: line, range: range) else { return nil }
        guard let captured = Range(match.range(at: 1), in: line) else { return "" }
        return line[captured].trimmingCharacters(in: .whitespaces)
    }

    private static func regex(_ pattern: String) -> NSRegularExpression {
        try! NSRegularExpression(pattern: pattern, options: [.caseInsensitive])
    }
}
