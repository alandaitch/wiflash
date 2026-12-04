import AVFoundation
import CoreImage
import SwiftUI
import UIKit

/// Foto lista para leer.
struct Snapshot {
    let image: CGImage
    let orientation: CGImagePropertyOrientation
    let preview: UIImage

    init(image: CGImage, orientation: CGImagePropertyOrientation) {
        self.image = image
        self.orientation = orientation
        self.preview = UIImage(cgImage: image, scale: 1, orientation: UIImage.Orientation(orientation))
    }

    init?(data: Data) {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil),
              let image = CGImageSourceCreateImageAtIndex(source, 0, nil),
              let preview = UIImage(data: data) else { return nil }
        let properties = CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any]
        let raw = properties?[kCGImagePropertyOrientation] as? UInt32 ?? 1
        self.image = image
        self.orientation = CGImagePropertyOrientation(rawValue: raw) ?? .up
        self.preview = preview
    }
}

/// Maneja la cámara trasera, saca fotos y entrega cuadros en vivo.
/// El estado mutable solo se toca dentro de `queue`. Por eso es seguro compartirla entre hilos.
final class Camera: NSObject, AVCapturePhotoCaptureDelegate, AVCaptureVideoDataOutputSampleBufferDelegate, @unchecked Sendable {
    enum Failure: Error { case unavailable, unreadable }

    let session = AVCaptureSession()
    /// Recibe cada cuadro en vivo. Asignalo antes de `start()`.
    var onFrame: ((CVPixelBuffer, CGImagePropertyOrientation) -> Void)?

    private let output = AVCapturePhotoOutput()
    private let videoOutput = AVCaptureVideoDataOutput()
    private let queue = DispatchQueue(label: "wiflash.camera")
    private let frameQueue = DispatchQueue(label: "wiflash.frames")
    private var rotation: AVCaptureDevice.RotationCoordinator?
    private var pending: CheckedContinuation<Snapshot, Error>?
    private var isConfigured = false
    #if targetEnvironment(simulator)
    fileprivate var sampleTimer: DispatchSourceTimer?
    #endif

    /// Pide permiso y arranca la cámara. Devuelve false si no hay permiso.
    func start() async -> Bool {
        guard await AVCaptureDevice.requestAccess(for: .video) else { return false }
        queue.async { [self] in
            if !isConfigured { configure() }
            if isConfigured, !session.isRunning { session.startRunning() }
            #if targetEnvironment(simulator)
            feedSampleFrames()
            #endif
        }
        return true
    }

    func stop() {
        queue.async { [self] in
            if session.isRunning { session.stopRunning() }
            #if targetEnvironment(simulator)
            sampleTimer?.cancel()
            sampleTimer = nil
            #endif
        }
    }

    func captureOutput(_ output: AVCaptureOutput, didOutput sampleBuffer: CMSampleBuffer, from connection: AVCaptureConnection) {
        guard let buffer = sampleBuffer.imageBuffer else { return }
        onFrame?(buffer, frameOrientation)
    }

    /// Los cuadros llegan acostados. Indicá a Vision cómo enderezarlos según el iPhone.
    private var frameOrientation: CGImagePropertyOrientation {
        switch Int(rotation?.videoRotationAngleForHorizonLevelCapture ?? 90) {
        case 90: .right
        case 180: .down
        case 270: .left
        default: .up
        }
    }

    func capture() async throws -> Snapshot {
        #if targetEnvironment(simulator)
        // El simulador no tiene cámara. Usá la imagen de WIFLASH_SAMPLE para probar.
        if let path = ProcessInfo.processInfo.environment["WIFLASH_SAMPLE"],
           let data = FileManager.default.contents(atPath: path),
           let snapshot = Snapshot(data: data) { return snapshot }
        #endif
        return try await withCheckedThrowingContinuation { continuation in
            queue.async { [self] in
                guard isConfigured, pending == nil else {
                    continuation.resume(throwing: Failure.unavailable)
                    return
                }
                pending = continuation
                // Rotá la foto según cómo sostenés el iPhone.
                if let connection = output.connection(with: .video),
                   let angle = rotation?.videoRotationAngleForHorizonLevelCapture,
                   connection.isVideoRotationAngleSupported(angle) {
                    connection.videoRotationAngle = angle
                }
                let settings = AVCapturePhotoSettings()
                settings.photoQualityPrioritization = .balanced
                output.capturePhoto(with: settings, delegate: self)
            }
        }
    }

    func photoOutput(_ output: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        let result: Result<Snapshot, Error>
        if let error {
            result = .failure(error)
        } else if let data = photo.fileDataRepresentation(), let snapshot = Snapshot(data: data) {
            result = .success(snapshot)
        } else {
            result = .failure(Failure.unreadable)
        }
        queue.async { [self] in
            pending?.resume(with: result)
            pending = nil
        }
    }

    private func configure() {
        session.beginConfiguration()
        defer { session.commitConfiguration() }
        session.sessionPreset = .photo
        guard let device = Self.backCamera(),
              let input = try? AVCaptureDeviceInput(device: device),
              session.canAddInput(input), session.canAddOutput(output) else { return }
        session.addInput(input)
        session.addOutput(output)
        output.maxPhotoQualityPrioritization = .balanced
        videoOutput.alwaysDiscardsLateVideoFrames = true
        videoOutput.setSampleBufferDelegate(self, queue: frameQueue)
        if session.canAddOutput(videoOutput) { session.addOutput(videoOutput) }
        tune(device)
        rotation = AVCaptureDevice.RotationCoordinator(device: device, previewLayer: nil)
        isConfigured = true
    }

    /// Prefiere las cámaras múltiples. El sistema pasa solo al lente macro cuando acercás el papel.
    private static func backCamera() -> AVCaptureDevice? {
        AVCaptureDevice.DiscoverySession(
            deviceTypes: [.builtInTripleCamera, .builtInDualWideCamera, .builtInWideAngleCamera],
            mediaType: .video,
            position: .back
        ).devices.first
    }

    private func tune(_ device: AVCaptureDevice) {
        guard (try? device.lockForConfiguration()) != nil else { return }
        defer { device.unlockForConfiguration() }
        // Arrancá en el lente principal (1x) y no en el ultra gran angular.
        if let main = device.virtualDeviceSwitchOverVideoZoomFactors.first {
            device.videoZoomFactor = CGFloat(truncating: main)
        }
        if device.isFocusModeSupported(.continuousAutoFocus) { device.focusMode = .continuousAutoFocus }
        if device.isAutoFocusRangeRestrictionSupported { device.autoFocusRangeRestriction = .near }
    }
}

#if targetEnvironment(simulator)
extension Camera {
    /// Imagen de WIFLASH_SAMPLE. Reemplaza la vista de la cámara en las capturas del simulador.
    static var sampleImage: UIImage? {
        ProcessInfo.processInfo.environment["WIFLASH_SAMPLE"].flatMap { UIImage(contentsOfFile: $0) }
    }

    /// El simulador no tiene cámara. Repetí la imagen de WIFLASH_SAMPLE como si fuera video.
    private func feedSampleFrames() {
        guard sampleTimer == nil,
              let path = ProcessInfo.processInfo.environment["WIFLASH_SAMPLE"],
              let data = FileManager.default.contents(atPath: path),
              let snapshot = Snapshot(data: data) else { return }
        var buffer: CVPixelBuffer?
        let attributes = [kCVPixelBufferIOSurfacePropertiesKey: [:]] as CFDictionary
        CVPixelBufferCreate(nil, snapshot.image.width, snapshot.image.height, kCVPixelFormatType_32BGRA, attributes, &buffer)
        guard let buffer else { return }
        CIContext().render(CIImage(cgImage: snapshot.image), to: buffer)
        let timer = DispatchSource.makeTimerSource(queue: frameQueue)
        timer.schedule(deadline: .now() + 1, repeating: 0.25)
        timer.setEventHandler { [weak self] in self?.onFrame?(buffer, snapshot.orientation) }
        timer.resume()
        sampleTimer = timer
    }
}
#endif

extension UIImage.Orientation {
    init(_ orientation: CGImagePropertyOrientation) {
        switch orientation {
        case .up: self = .up
        case .upMirrored: self = .upMirrored
        case .down: self = .down
        case .downMirrored: self = .downMirrored
        case .left: self = .left
        case .leftMirrored: self = .leftMirrored
        case .right: self = .right
        case .rightMirrored: self = .rightMirrored
        }
    }
}

/// Muestra lo que ve la cámara.
struct CameraPreview: UIViewRepresentable {
    let session: AVCaptureSession

    func makeUIView(context: Context) -> PreviewView {
        let view = PreviewView()
        view.previewLayer.session = session
        view.previewLayer.videoGravity = .resizeAspectFill
        return view
    }

    func updateUIView(_ uiView: PreviewView, context: Context) {}

    final class PreviewView: UIView {
        override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
        var previewLayer: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }
    }
}
