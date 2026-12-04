import FoundationModels
import SwiftUI

/// Estado de Apple Intelligence en este iPhone.
enum AIStatus {
    case ready
    case disabled
    case downloading
    case unsupported

    static var current: AIStatus {
        #if targetEnvironment(simulator)
        // El simulador copia el estado de la Mac. Forzá el estado con WIFLASH_AI=off u on para probar.
        switch ProcessInfo.processInfo.environment["WIFLASH_AI"] {
        case "off": return .disabled
        case "on": return .ready
        default: break
        }
        #endif
        return switch SystemLanguageModel.default.availability {
        case .available: .ready
        case .unavailable(.appleIntelligenceNotEnabled): .disabled
        case .unavailable(.modelNotReady): .downloading
        case .unavailable: .unsupported
        }
    }

    /// Solo vale la pena avisar cuando el usuario puede hacer algo.
    var needsGuide: Bool { self == .disabled || self == .downloading }

    var chip: String {
        self == .downloading
            ? String(localized: "Apple Intelligence is downloading")
            : String(localized: "Turn on Apple Intelligence to read better")
    }
}

/// Explica cómo activar Apple Intelligence. iOS no deja abrir esa pantalla de Ajustes desde una app.
struct AIGuideSheet: View {
    let status: AIStatus
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                content
                    .padding(.horizontal, 24)
                    .padding(.top, 32)
            }
            Button("Got it") { dismiss() }
                .buttonStyle(.glassProminent)
                .controlSize(.large)
                .padding(24)
        }
        .presentationDetents([.fraction(0.75), .large])
    }

    private var content: some View {
        VStack(alignment: .leading, spacing: 20) {
            Image(systemName: "apple.intelligence")
                .font(.system(size: 44))
                .symbolRenderingMode(.multicolor)

            if status == .downloading {
                Text("Apple Intelligence is downloading")
                    .font(.title2.bold())
                Text("Keep your iPhone on Wi‑Fi and charging. Meanwhile, Wiflash reads without AI.")
                    .foregroundStyle(.secondary)
            } else {
                Text("Turn on Apple Intelligence")
                    .font(.title2.bold())
                Text("Wiflash reads handwriting better with Apple Intelligence. Everything stays on your iPhone.")
                    .foregroundStyle(.secondary)
                VStack(alignment: .leading, spacing: 12) {
                    step(1, "Open the **Settings** app.")
                    step(2, "Go to **Apple Intelligence & Siri**.")
                    step(3, "Turn on **Apple Intelligence**.")
                    step(4, "Wait for the download. The first time it needs Wi‑Fi.")
                }
                Text("Don’t see the option? Use the same language for your iPhone and Siri.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func step(_ number: Int, _ text: LocalizedStringKey) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            Text(verbatim: "\(number)")
                .font(.subheadline.bold().monospacedDigit())
                .frame(width: 26, height: 26)
                .background(.tint.opacity(0.25), in: .circle)
            Text(text)
        }
    }
}
