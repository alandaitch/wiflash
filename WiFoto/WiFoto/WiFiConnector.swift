import NetworkExtension

/// Une el iPhone a una red WiFi.
enum WiFiConnector {
    enum Failure: LocalizedError {
        case cancelled
        case invalidPassword
        case notJoined

        var errorDescription: String? {
            switch self {
            case .cancelled: String(localized: "You canceled the connection.")
            case .invalidPassword: String(localized: "The password must be 8 to 64 characters. Check it.")
            case .notJoined: String(localized: "Couldn’t connect. Check the network and password.")
            }
        }
    }

    static func connect(ssid: String, password: String) async throws {
        if !password.isEmpty, !(8...64).contains(password.count) { throw Failure.invalidPassword }

        let configuration = password.isEmpty
            ? NEHotspotConfiguration(ssid: ssid)
            : NEHotspotConfiguration(ssid: ssid, passphrase: password, isWEP: false)
        configuration.joinOnce = false

        do {
            try await NEHotspotConfigurationManager.shared.apply(configuration)
        } catch let error as NSError where error.domain == NEHotspotConfigurationErrorDomain {
            switch NEHotspotConfigurationError(rawValue: error.code) {
            case .alreadyAssociated: return
            case .userDenied: throw Failure.cancelled
            case .invalidWPAPassphrase: throw Failure.invalidPassword
            // iOS devuelve errores genéricos en inglés. Mostrá un mensaje claro.
            default: throw Failure.notJoined
            }
        }

        // iOS confirma el pedido antes de unirse. Esperá hasta ver la red activa.
        guard await waitUntilJoined(ssid) else { throw Failure.notJoined }
    }

    private static func waitUntilJoined(_ ssid: String) async -> Bool {
        for _ in 0..<16 {
            if await NEHotspotNetwork.fetchCurrent()?.ssid == ssid { return true }
            try? await Task.sleep(for: .milliseconds(500))
        }
        return false
    }
}
