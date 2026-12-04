import Foundation

/// Red y contraseña leídas de una foto.
struct WiFiCredentials: Equatable {
    var ssid: String
    var password: String
}

/// Motor que interpretó la foto.
enum ReadingEngine {
    case appleIntelligence
    case basic

    var caption: String {
        switch self {
        case .appleIntelligence: String(localized: "Read with Apple Intelligence, offline")
        case .basic: String(localized: "Read without Apple Intelligence. Double-check the details.")
        }
    }
}
