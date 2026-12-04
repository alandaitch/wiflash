import CoreImage
import CoreVideo
import Foundation
import ImageIO

/// Busca una red escrita mientras la cámara está abierta, sin apretar el disparador.
/// El estado mutable solo se toca bajo `lock`. Por eso es seguro compartirlo entre hilos.
final class LiveScanner: @unchecked Sendable {
    /// Avisa cuando la misma red aparece en dos lecturas seguidas.
    var onDetect: (@MainActor ([String], Snapshot) -> Void)?
    /// Avisa cuando la red deja de verse.
    var onLost: (@MainActor () -> Void)?

    /// Pausa entre lecturas. Cuida la batería.
    private let interval: TimeInterval = 0.4
    /// Lecturas vacías seguidas antes de esconder la sugerencia.
    private let missesToLose = 4

    private let lock = NSLock()
    private let context = CIContext()
    private var busy = false
    private var lastRun = Date.distantPast
    private var last: WiFiCredentials?
    private var reported: WiFiCredentials?
    private var misses = 0

    /// Recibe los cuadros de la cámara. Lee uno por vez y descarta el resto.
    func process(_ buffer: CVPixelBuffer, orientation: CGImagePropertyOrientation) {
        let ready = lock.withLock {
            guard !busy, Date().timeIntervalSince(lastRun) >= interval else { return false }
            busy = true
            return true
        }
        guard ready else { return }

        Task.detached(priority: .utility) { [self] in
            let lines = (try? await TextReader.lines(in: buffer, orientation: orientation)) ?? []
            let candidate = HeuristicParser.parse(lines, requireLabel: true)
            let event = lock.withLock { update(with: candidate) }
            switch event {
            case .detected:
                if let image = context.createCGImage(CIImage(cvPixelBuffer: buffer), from: CGRect(x: 0, y: 0, width: CVPixelBufferGetWidth(buffer), height: CVPixelBufferGetHeight(buffer))) {
                    let frame = Snapshot(image: image, orientation: orientation)
                    await MainActor.run { onDetect?(lines, frame) }
                }
            case .lost:
                await MainActor.run { onLost?() }
            case .none:
                break
            }
            lock.withLock {
                busy = false
                lastRun = Date()
            }
        }
    }

    /// Olvida lo detectado. Sirve al volver a la cámara.
    func reset() {
        lock.withLock {
            last = nil
            reported = nil
            misses = 0
        }
    }

    private enum Event { case detected, lost }

    /// Exige dos lecturas iguales seguidas. Evita mostrar lecturas a medias.
    private func update(with candidate: WiFiCredentials?) -> Event? {
        guard let candidate else {
            last = nil
            misses += 1
            guard misses == missesToLose, reported != nil else { return nil }
            reported = nil
            return .lost
        }
        misses = 0
        defer { last = candidate }
        guard candidate == last, candidate != reported else { return nil }
        reported = candidate
        return .detected
    }
}
