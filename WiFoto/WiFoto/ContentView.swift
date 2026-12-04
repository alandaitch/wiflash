import SwiftUI

struct ContentView: View {
    @State private var model = AppModel()
    @Environment(\.scenePhase) private var scenePhase
    @FocusState private var focus: Field?
    @State private var showGuide = false

    private enum Field { case ssid, password }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            CameraPreview(session: model.camera.session).ignoresSafeArea()
            #if targetEnvironment(simulator)
            if let sample = Camera.sampleImage { fullScreen(sample) }
            #endif
            if let photo = model.photo { fullScreen(photo) }
            controls
        }
        .statusBarHidden()
        .sheet(isPresented: $showGuide) { AIGuideSheet(status: AIStatus.current) }
        .sensoryFeedback(.impact(weight: .medium), trigger: model.phase) { _, new in new == .reading }
        .sensoryFeedback(.success, trigger: model.phase) { _, new in new == .connected }
        .sensoryFeedback(.selection, trigger: model.suggestion?.credentials) { _, new in new != nil }
        .onChange(of: scenePhase, initial: true) { _, phase in
            switch phase {
            case .active: Task { await model.resume() }
            case .background: model.reset()
            default: break
            }
        }
    }

    private var controls: some View {
        VStack(spacing: 16) {
            switch model.phase {
            case .camera:
                if model.cameraDenied {
                    Spacer()
                    permissionCard
                    Spacer()
                } else {
                    badge(model.message.map { Text($0) } ?? Text("Point at the paper with the network and password"))
                    if AIStatus.current.needsGuide { aiChip }
                    Spacer()
                    if let suggestion = model.suggestion {
                        suggestionCard(suggestion)
                            .transition(.move(edge: .bottom).combined(with: .opacity))
                    }
                    shutter
                }
            case .reading:
                Spacer()
                HStack(spacing: 10) {
                    ProgressView().tint(.white)
                    Text("Reading…")
                }
                .font(.headline)
                .padding(.horizontal, 22)
                .padding(.vertical, 14)
                .glassEffect()
                Spacer()
            case .review, .connecting:
                Spacer()
                reviewCard
            case .connected:
                Spacer()
                connectedCard
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
        .animation(.snappy, value: model.phase)
        .animation(.snappy, value: model.suggestion?.credentials)
    }

    private func fullScreen(_ image: UIImage) -> some View {
        Color.clear
            .overlay(Image(uiImage: image).resizable().scaledToFill())
            .clipped()
            .ignoresSafeArea()
    }

    private func badge(_ text: Text) -> some View {
        text
            .font(.subheadline.weight(.medium))
            .multilineTextAlignment(.center)
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
            .glassEffect()
            .padding(.top, 12)
    }

    private var aiChip: some View {
        Button {
            showGuide = true
        } label: {
            Label(AIStatus.current.chip, systemImage: "exclamationmark.triangle.fill")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(.orange)
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
        }
        .buttonStyle(.plain)
        .glassEffect(.regular.interactive())
    }

    private func suggestionCard(_ suggestion: AppModel.Suggestion) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Label("Network found", systemImage: "wifi")
                .font(.caption.weight(.semibold))
                .foregroundStyle(.secondary)
            VStack(alignment: .leading, spacing: 4) {
                Text(suggestion.credentials.ssid)
                    .font(.title3.bold())
                (suggestion.credentials.password.isEmpty ? Text("No password") : Text(verbatim: suggestion.credentials.password))
                    .font(.body.monospaced())
                    .foregroundStyle(.secondary)
            }
            .lineLimit(1)
            .truncationMode(.middle)
            Button {
                Task { await model.acceptSuggestion() }
            } label: {
                Text("Connect").bold().frame(maxWidth: .infinity)
            }
            .buttonStyle(.glassProminent)
            .controlSize(.large)
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassEffect(.regular, in: .rect(cornerRadius: 28))
    }

    private var connectedCard: some View {
        VStack(spacing: 14) {
            Image(systemName: "checkmark.circle.fill")
                .font(.system(size: 52))
                .foregroundStyle(.green)
            Text("Connected to \(model.ssid)")
                .font(.title3.bold())
                .multilineTextAlignment(.center)
            Text("You can leave the app now.")
                .foregroundStyle(.secondary)
            Button("Scan another network", systemImage: "camera") { model.retake() }
                .buttonStyle(.glass)
                .controlSize(.large)
        }
        .padding(24)
        .frame(maxWidth: .infinity)
        .glassEffect(.regular, in: .rect(cornerRadius: 32))
    }

    private var shutter: some View {
        Button {
            Task { await model.shoot() }
        } label: {
            ZStack {
                Circle().strokeBorder(.white, lineWidth: 5).frame(width: 82, height: 82)
                Circle().fill(.white).frame(width: 66, height: 66)
            }
            .contentShape(Circle())
        }
        .buttonStyle(ShutterStyle())
        .accessibilityLabel("Take photo")
        .padding(.bottom, 24)
    }

    private var reviewCard: some View {
        VStack(alignment: .leading, spacing: 14) {
            field("Network", text: $model.ssid, field: .ssid, monospaced: false)
            field("Password", text: $model.password, field: .password, monospaced: true)

            if let message = model.message {
                Label(message, systemImage: "exclamationmark.triangle.fill")
                    .font(.subheadline)
                    .foregroundStyle(.orange)
            }

            HStack(spacing: 12) {
                Button("New photo", systemImage: "camera") { model.retake() }
                    .buttonStyle(.glass)

                Button {
                    focus = nil
                    Task { await model.connect() }
                } label: {
                    Group {
                        if model.phase == .connecting {
                            ProgressView()
                        } else {
                            Text("Connect").bold()
                        }
                    }
                    .frame(maxWidth: .infinity)
                }
                .buttonStyle(.glassProminent)
                .disabled(model.phase == .connecting || model.ssid.trimmingCharacters(in: .whitespaces).isEmpty)
            }
            .controlSize(.large)

            if let engine = model.engine {
                Text(engine.caption)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity)
            }
            if model.engine == .basic, AIStatus.current.needsGuide {
                Button("How to turn on Apple Intelligence", systemImage: "exclamationmark.triangle.fill") { showGuide = true }
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.orange)
                    .frame(maxWidth: .infinity)
            }
        }
        .padding(20)
        .glassEffect(.regular, in: .rect(cornerRadius: 32))
    }

    private func field(_ title: LocalizedStringKey, text: Binding<String>, field: Field, monospaced: Bool) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title)
                .font(.caption.weight(.semibold))
                .foregroundStyle(.secondary)
                .textCase(.uppercase)
            TextField(title, text: text)
                .font(monospaced ? .title3.monospaced() : .title3)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .focused($focus, equals: field)
                .submitLabel(field == .ssid ? .next : .done)
                .onSubmit { focus = field == .ssid ? .password : nil }
                .padding(.horizontal, 14)
                .padding(.vertical, 12)
                .background(.black.opacity(0.35), in: .rect(cornerRadius: 14))
        }
    }

    private var permissionCard: some View {
        VStack(spacing: 14) {
            Image(systemName: "camera.fill").font(.largeTitle)
            Text("Wiflash needs the camera to read the paper.")
                .multilineTextAlignment(.center)
            Button("Open Settings") {
                if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
            }
            .buttonStyle(.glassProminent)
        }
        .padding(24)
        .glassEffect(.regular, in: .rect(cornerRadius: 32))
    }
}

/// Achica el disparador mientras lo apretás.
private struct ShutterStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.9 : 1)
            .animation(.snappy(duration: 0.15), value: configuration.isPressed)
    }
}
