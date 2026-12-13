import Photos
import SwiftUI

/// Muestra un PHAsset recortado para llenar su espacio (como "aspect fill").
struct AssetImage: View {
    let asset: PHAsset
    /// Tamaño aproximado en puntos, para pedir la imagen con la resolución justa.
    let targetSize: CGSize

    @Environment(\.displayScale) private var displayScale
    @State private var image: UIImage?

    var body: some View {
        Color(uiColor: .tertiarySystemFill)
            .overlay {
                if let image {
                    Image(uiImage: image)
                        .resizable()
                        .scaledToFill()
                }
            }
            .clipped()
            .task(id: asset.localIdentifier) {
                let pixels = CGSize(
                    width: max(targetSize.width, 1) * displayScale,
                    height: max(targetSize.height, 1) * displayScale
                )
                image = await ImageLoader.load(asset, size: pixels)
            }
    }
}

enum ImageLoader {
    private static let manager = PHCachingImageManager()

    static func load(_ asset: PHAsset, size: CGSize) async -> UIImage? {
        await withCheckedContinuation { continuation in
            let options = PHImageRequestOptions()
            // Con highQualityFormat el resultado llega una sola vez.
            options.deliveryMode = .highQualityFormat
            options.resizeMode = .fast
            options.isNetworkAccessAllowed = true   // fotos guardadas en iCloud
            manager.requestImage(
                for: asset,
                targetSize: size,
                contentMode: .aspectFill,
                options: options
            ) { image, _ in
                continuation.resume(returning: image)
            }
        }
    }
}
