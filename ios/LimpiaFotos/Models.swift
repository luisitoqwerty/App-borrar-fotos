import Photos
import SwiftUI

/// Id del grupo "Recientes" (no es un mes).
let recentGroupId = "recientes"

/// Cuántas fotos entran en "Recientes".
let recentCount = 100

let yearPrefix = "anio-"

func yearGroupId(_ year: Int) -> String { "\(yearPrefix)\(year)" }

/// Una foto de la galería.
struct Photo: Identifiable, Hashable {
    let id: String          // localIdentifier del PHAsset
    let asset: PHAsset
    let date: Date
    let monthKey: String    // "2026-12"
    let year: Int
}

struct MonthGroup: Identifiable {
    let id: String          // "2026-12"
    let year: Int
    let title: String       // "Diciembre 2026"
    let photos: [Photo]
}

struct YearGroup: Identifiable {
    let year: Int
    let months: [MonthGroup]
    var id: String { yearGroupId(year) }
    var photoCount: Int { months.reduce(0) { $0 + $1.photos.count } }
}

/// Progreso de un grupo de fotos.
struct ReviewProgress {
    let total: Int
    let decided: Int
    let toDelete: Int
    var fraction: Double { total == 0 ? 0 : Double(decided) / Double(total) }
    var percent: Int { total == 0 ? 0 : decided * 100 / total }
    var completed: Bool { total > 0 && decided == total }
}

/// Pantallas a las que se navega desde la principal.
enum Route: Hashable {
    case swipe(String)
    case grid(String)
}

extension Color {
    static let deleteRed = Color(red: 0.898, green: 0.224, blue: 0.208)
    static let keepGreen = Color(red: 0.263, green: 0.627, blue: 0.278)
    static let appBackground = Color(uiColor: .systemGroupedBackground)
    static let cardBackground = Color(uiColor: .secondarySystemGroupedBackground)
}

enum Formatters {
    static let spanish = Locale(identifier: "es_ES")

    static let monthTitle: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = spanish
        formatter.dateFormat = "LLLL yyyy"
        return formatter
    }()

    static let monthKey: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM"
        return formatter
    }()

    static let photoDate: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = spanish
        formatter.dateFormat = "d 'de' MMMM 'de' yyyy"
        return formatter
    }()

    /// "diciembre 2026" → "Diciembre 2026"
    static func title(for date: Date) -> String {
        let text = monthTitle.string(from: date)
        return text.prefix(1).uppercased() + text.dropFirst()
    }
}
