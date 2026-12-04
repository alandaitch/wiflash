import CoreGraphics
import FoundationModels
import ImageIO

@Generable
struct ModelAnswer {
    @Guide(description: "Wi-Fi network name (SSID), copied exactly as written, without labels")
    var ssid: String

    @Guide(description: "Wi-Fi password, copied exactly character by character, without labels. Empty if there is none")
    var password: String
}

/// Interpreta el texto con el modelo de Apple Intelligence. Si no está disponible, usa reglas.
/// Corre en el hilo principal para que la foto y la lectura en vivo no compartan sesión.
@MainActor
final class CredentialExtractor {
    private var session: LanguageModelSession?

    private static let instructions = """
        You read OCR text from a photo of a note where someone handwrote the credentials of a Wi-Fi network.
        Find the network name (SSID) and the password.
        Rules:
        - Copy both values exactly as written. Keep uppercase, lowercase, digits, symbols and inner spaces.
        - Never translate, fix spelling, or complete a value.
        - Remove labels such as Red, WiFi, Wi-Fi, SSID, Nombre, Network, Usuario, Rede, Réseau, WLAN, Rete, Clave, Contraseña, Pass, Password, Key, PW, Senha, Mot de passe, Passwort, Schlüssel, Chiave, and the separators after them.
        - Ignore unrelated text such as greetings, prices, dates, menu items or URLs.
        - Without labels, the network name usually comes first and the password second.
        - If there is no password, return an empty password.
        """

    private static let options = GenerationOptions(samplingMode: .greedy)

    /// Cargá el modelo antes de la foto para responder más rápido.
    func prepare() {
        guard session == nil, SystemLanguageModel.default.isAvailable else { return }
        let session = LanguageModelSession(instructions: Self.instructions)
        session.prewarm()
        self.session = session
    }

    func extract(lines: [String], image: CGImage, orientation: CGImagePropertyOrientation) async -> (WiFiCredentials, ReadingEngine)? {
        if SystemLanguageModel.default.isAvailable,
           let credentials = await askModel(lines: lines, image: image, orientation: orientation) {
            return (credentials, .appleIntelligence)
        }
        guard let credentials = HeuristicParser.parse(lines) else { return nil }
        return (credentials, .basic)
    }

    private func askModel(lines: [String], image: CGImage, orientation: CGImagePropertyOrientation) async -> WiFiCredentials? {
        defer { prepare() }
        let text = Self.prompt(for: lines)

        // iOS 27 suma visión al modelo. Mandá la foto para corregir errores del OCR.
        if #available(iOS 27.0, *), SystemLanguageModel.default.capabilities.contains(.vision) {
            do {
                let answer = try await takeSession().respond(generating: ModelAnswer.self, options: Self.options) {
                    text
                    "Photo of the note. Use it to fix OCR mistakes such as 0/O, 1/l/I or 5/S."
                    Attachment(image, orientation: orientation)
                }
                if let credentials = answer.content.credentials { return credentials }
            } catch {}
        }

        guard !lines.isEmpty else { return nil }
        let answer = try? await takeSession().respond(to: text, generating: ModelAnswer.self, options: Self.options)
        return answer?.content.credentials
    }

    /// Usá la sesión precargada una sola vez. Cada pedido arranca con historial limpio.
    private func takeSession() -> LanguageModelSession {
        defer { session = nil }
        return session ?? LanguageModelSession(instructions: Self.instructions)
    }

    private static func prompt(for lines: [String]) -> String {
        let body = lines.isEmpty ? "(no text detected)" : lines.joined(separator: "\n")
        return "OCR text from the note, one line per row:\n\(body)"
    }
}

private extension ModelAnswer {
    var credentials: WiFiCredentials? {
        let ssid = ssid.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !ssid.isEmpty else { return nil }
        return WiFiCredentials(ssid: ssid, password: password.trimmingCharacters(in: .whitespacesAndNewlines))
    }
}
