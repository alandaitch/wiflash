import CoreGraphics
import CoreVideo
import Foundation
import ImageIO
import Vision

/// Lee el texto de una foto o de la cámara con Vision. Corre en el iPhone, sin internet.
enum TextReader {
    /// Devuelve los renglones de una foto en orden de lectura.
    static func lines(in image: CGImage, orientation: CGImagePropertyOrientation) async throws -> [String] {
        rows(from: try await request().perform(on: image, orientation: orientation))
    }

    /// Devuelve los renglones de un cuadro de video en orden de lectura.
    static func lines(in buffer: CVPixelBuffer, orientation: CGImagePropertyOrientation) async throws -> [String] {
        rows(from: try await request().perform(on: buffer, orientation: orientation))
    }

    private static func request() -> RecognizeTextRequest {
        var request = RecognizeTextRequest()
        request.recognitionLevel = .accurate
        request.recognitionLanguages = [Locale.Language(identifier: "es-ES"), Locale.Language(identifier: "en-US")]
        // Desactivá la corrección. Una contraseña no es una palabra del diccionario.
        request.usesLanguageCorrection = false
        return request
    }

    private struct Fragment {
        let text: String
        let minX: CGFloat
        let midY: CGFloat
        let height: CGFloat
    }

    /// Une los fragmentos que comparten renglón. Vision ubica el origen abajo a la izquierda.
    private static func rows(from observations: [RecognizedTextObservation]) -> [String] {
        let fragments = observations.compactMap { observation -> Fragment? in
            guard let text = observation.topCandidates(1).first?.string.trimmingCharacters(in: .whitespaces),
                  !text.isEmpty else { return nil }
            let box = observation.boundingBox
            return Fragment(text: text, minX: box.origin.x, midY: box.origin.y + box.height / 2, height: box.height)
        }
        var rows: [[Fragment]] = []
        for fragment in fragments.sorted(by: { $0.midY > $1.midY }) {
            let index = rows.firstIndex { row in
                abs(row[0].midY - fragment.midY) < min(row[0].height, fragment.height) / 2
            }
            if let index {
                rows[index].append(fragment)
            } else {
                rows.append([fragment])
            }
        }
        return rows.map { row in
            row.sorted { $0.minX < $1.minX }.map(\.text).joined(separator: " ")
        }
    }
}
