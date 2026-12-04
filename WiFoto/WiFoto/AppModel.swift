import Observation
import SwiftUI

/// Estado de la app: cámara, lectura, revisión y conexión.
@MainActor @Observable
final class AppModel {
    enum Phase { case camera, reading, review, connecting, connected }

    /// Red detectada en vivo, antes de sacar la foto.
    struct Suggestion {
        let credentials: WiFiCredentials
        let engine: ReadingEngine
        let frame: Snapshot
    }

    var phase: Phase = .camera
    var photo: UIImage?
    var ssid = ""
    var password = ""
    var engine: ReadingEngine?
    var message: String?
    var cameraDenied = false
    var suggestion: Suggestion?

    @ObservationIgnored let camera = Camera()
    @ObservationIgnored private let extractor = CredentialExtractor()
    @ObservationIgnored private let scanner = LiveScanner()
    @ObservationIgnored private var isRefining = false

    init() {
        camera.onFrame = { [scanner] buffer, orientation in scanner.process(buffer, orientation: orientation) }
        scanner.onDetect = { [weak self] lines, frame in
            Task { await self?.offer(lines: lines, frame: frame) }
        }
        scanner.onLost = { [weak self] in self?.suggestion = nil }
    }

    /// Arranca la cámara cuando la app queda en pantalla.
    func resume() async {
        guard phase == .camera else { return }
        cameraDenied = !(await camera.start())
        extractor.prepare()
    }

    /// Refina la detección en vivo con Apple Intelligence y la ofrece.
    private func offer(lines: [String], frame: Snapshot) async {
        guard phase == .camera, !isRefining else { return }
        isRefining = true
        defer { isRefining = false }
        let result = await extractor.extract(lines: lines, image: frame.image, orientation: frame.orientation)
        guard phase == .camera, let (credentials, engine) = result else { return }
        suggestion = Suggestion(credentials: credentials, engine: engine, frame: frame)
    }

    /// Conecta con la red detectada en vivo. Si falla, deja los datos para corregir.
    func acceptSuggestion() async {
        guard phase == .camera, let suggestion else { return }
        self.suggestion = nil
        photo = suggestion.frame.preview
        ssid = suggestion.credentials.ssid
        password = suggestion.credentials.password
        engine = suggestion.engine
        camera.stop()
        await connect()
    }

    func shoot() async {
        guard phase == .camera else { return }
        phase = .reading
        message = nil
        suggestion = nil
        do {
            let snapshot = try await camera.capture()
            photo = snapshot.preview
            camera.stop()
            let lines = (try? await TextReader.lines(in: snapshot.image, orientation: snapshot.orientation)) ?? []
            let result = await extractor.extract(lines: lines, image: snapshot.image, orientation: snapshot.orientation)
            // Descartá el resultado si la app volvió a la cámara mientras leía.
            guard phase == .reading else { return }
            if let (credentials, engine) = result {
                ssid = credentials.ssid
                password = credentials.password
                self.engine = engine
            } else {
                message = String(localized: "Couldn’t find a network. Move closer to the paper or type it in.")
            }
            phase = .review
        } catch {
            phase = .camera
            message = String(localized: "Couldn’t take the photo. Try again.")
        }
    }

    func connect() async {
        let ssid = ssid.trimmingCharacters(in: .whitespacesAndNewlines)
        let password = password.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !ssid.isEmpty else { return }
        phase = .connecting
        message = nil
        do {
            try await WiFiConnector.connect(ssid: ssid, password: password)
            self.ssid = ssid
            phase = .connected
        } catch {
            phase = .review
            message = error.localizedDescription
        }
    }

    /// Vuelve a la cámara y descarta la foto.
    func retake() {
        reset()
        Task { await resume() }
    }

    func reset() {
        phase = .camera
        photo = nil
        ssid = ""
        password = ""
        engine = nil
        message = nil
        suggestion = nil
        scanner.reset()
    }
}
