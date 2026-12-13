import Observation
import Photos
import SwiftUI

/// Estado de la app: fotos, decisiones, contadores de revisión y guardado del progreso.
@MainActor
@Observable
final class PhotoStore {

    private(set) var authorization: PHAuthorizationStatus = PHPhotoLibrary.authorizationStatus(for: .readWrite)
    private(set) var photos: [Photo] = []
    private(set) var months: [MonthGroup] = []
    private(set) var years: [YearGroup] = []
    /// true cuando ya se leyó la galería al menos una vez.
    private(set) var loaded = false

    /// Decisiones por foto: true = borrar, false = conservar. Sin entrada = pendiente.
    private(set) var marks: [String: Bool] = [:]
    /// Veces que se ha completado la revisión de cada mes ("2026-12" → 2).
    private(set) var reviewCounts: [String: Int] = [:]
    private(set) var groupByYear = true
    /// Años desplegados en la pantalla principal.
    var expandedYears: Set<Int> = []

    @ObservationIgnored private var monthById: [String: MonthGroup] = [:]
    /// Meses cuya revisión ya se contó; evita contar dos veces la misma revisión.
    @ObservationIgnored private var completedMonths: Set<String> = []
    @ObservationIgnored private var saveTask: Task<Void, Never>?
    @ObservationIgnored private var isLoading = false
    private let defaults = UserDefaults.standard

    var isAuthorized: Bool { authorization == .authorized || authorization == .limited }
    var isLimited: Bool { authorization == .limited }
    var recent: [Photo] { Array(photos.prefix(recentCount)) }

    init() {
        for id in defaults.stringArray(forKey: Keys.delete) ?? [] { marks[id] = true }
        for id in defaults.stringArray(forKey: Keys.keep) ?? [] { marks[id] = false }
        reviewCounts = defaults.dictionary(forKey: Keys.reviews) as? [String: Int] ?? [:]
        completedMonths = Set(defaults.stringArray(forKey: Keys.completed) ?? [])
        if defaults.object(forKey: Keys.groupByYear) != nil {
            groupByYear = defaults.bool(forKey: Keys.groupByYear)
        }
    }

    // MARK: - Acceso a Fotos

    func requestAccess() async {
        authorization = await PHPhotoLibrary.requestAuthorization(for: .readWrite)
        if isAuthorized { await load() }
    }

    func refreshAuthorization() {
        authorization = PHPhotoLibrary.authorizationStatus(for: .readWrite)
    }

    func load() async {
        guard isAuthorized, !isLoading else { return }
        isLoading = true
        defer { isLoading = false }

        let list = await Task.detached(priority: .userInitiated) { PhotoStore.fetchPhotos() }.value
        apply(list)
        loaded = true

        // Un mes que recibió fotos nuevas deja de estar completado (su contador se conserva).
        let before = completedMonths.count
        completedMonths = completedMonths.filter { id in
            guard let month = monthById[id] else { return true }
            return month.photos.allSatisfy { marks[$0.id] != nil }
        }
        if completedMonths.count != before { scheduleSave() }
    }

    /// Lee todas las imágenes, de la más nueva a la más antigua.
    nonisolated private static func fetchPhotos() -> [Photo] {
        let options = PHFetchOptions()
        options.sortDescriptors = [NSSortDescriptor(key: "creationDate", ascending: false)]
        let result = PHAsset.fetchAssets(with: .image, options: options)
        let calendar = Calendar.current
        var list: [Photo] = []
        list.reserveCapacity(result.count)
        result.enumerateObjects { asset, _, _ in
            let date = asset.creationDate ?? asset.modificationDate ?? Date(timeIntervalSince1970: 0)
            let parts = calendar.dateComponents([.year, .month], from: date)
            let year = parts.year ?? 1970
            let month = parts.month ?? 1
            list.append(Photo(
                id: asset.localIdentifier,
                asset: asset,
                date: date,
                monthKey: String(format: "%04d-%02d", year, month),
                year: year
            ))
        }
        return list
    }

    private func apply(_ list: [Photo]) {
        photos = list
        months = Dictionary(grouping: list, by: \.monthKey)
            .map { key, items in
                MonthGroup(id: key, year: items[0].year, title: Formatters.title(for: items[0].date), photos: items)
            }
            .sorted { $0.id > $1.id }
        monthById = Dictionary(uniqueKeysWithValues: months.map { ($0.id, $0) })
        years = Dictionary(grouping: months, by: \.year)
            .map { year, items in YearGroup(year: year, months: items.sorted { $0.id > $1.id }) }
            .sorted { $0.year > $1.year }
    }

    // MARK: - Grupos

    func photos(of groupId: String) -> [Photo] {
        if groupId == recentGroupId { return recent }
        if groupId.hasPrefix(yearPrefix) {
            let year = Int(groupId.dropFirst(yearPrefix.count))
            return photos.filter { $0.year == year }
        }
        return monthById[groupId]?.photos ?? []
    }

    func title(of groupId: String) -> String {
        if groupId == recentGroupId { return "Recientes" }
        if groupId.hasPrefix(yearPrefix) { return "Año \(groupId.dropFirst(yearPrefix.count))" }
        if let date = Formatters.monthKey.date(from: groupId) { return Formatters.title(for: date) }
        return groupId
    }

    func isMonth(_ groupId: String) -> Bool {
        groupId != recentGroupId && !groupId.hasPrefix(yearPrefix)
    }

    func progress(of list: [Photo]) -> ReviewProgress {
        var decided = 0
        var toDelete = 0
        for photo in list {
            switch marks[photo.id] {
            case true?:
                decided += 1
                toDelete += 1
            case false?:
                decided += 1
            case nil:
                break
            }
        }
        return ReviewProgress(total: list.count, decided: decided, toDelete: toDelete)
    }

    // MARK: - Decisiones

    func decide(_ photo: Photo, delete: Bool) {
        let wasPending = marks[photo.id] == nil
        marks[photo.id] = delete
        if wasPending, !completedMonths.contains(photo.monthKey),
           let month = monthById[photo.monthKey],
           month.photos.allSatisfy({ marks[$0.id] != nil }) {
            // Con esta foto se completó la revisión del mes: cuenta una revisión más.
            completedMonths.insert(photo.monthKey)
            reviewCounts[photo.monthKey, default: 0] += 1
        }
        scheduleSave()
    }

    /// Cambia una foto ya revisada entre "borrar" y "conservar" (el check del listado).
    func toggle(_ photo: Photo) {
        guard let current = marks[photo.id] else { return }
        marks[photo.id] = !current
        scheduleSave()
    }

    private func firstPendingIndex(_ list: [Photo]) -> Int {
        list.firstIndex { marks[$0.id] == nil } ?? list.count
    }

    func canStepBack(_ groupId: String) -> Bool {
        firstPendingIndex(photos(of: groupId)) > 0
    }

    /// Vuelve a la foto anterior: quita la decisión de la última foto revisada del grupo.
    /// Funciona también después de cerrar y abrir la app.
    func stepBack(_ groupId: String) -> (id: String, wasDelete: Bool)? {
        let list = photos(of: groupId)
        let index = firstPendingIndex(list) - 1
        guard index >= 0 else { return nil }
        let previous = list[index]
        guard let wasDelete = marks.removeValue(forKey: previous.id) else { return nil }
        if completedMonths.remove(previous.monthKey) != nil {
            // Se reabre una revisión ya contada: se descuenta hasta completarla otra vez.
            let count = (reviewCounts[previous.monthKey] ?? 1) - 1
            reviewCounts[previous.monthKey] = count > 0 ? count : nil
        }
        scheduleSave()
        return (previous.id, wasDelete)
    }

    /// Quita las decisiones del grupo para revisarlo otra vez (no borra fotos).
    func resetGroup(_ groupId: String) {
        let list = photos(of: groupId)
        for photo in list { marks[photo.id] = nil }
        for key in Set(list.map(\.monthKey)) { completedMonths.remove(key) }
        scheduleSave()
    }

    // MARK: - Pantalla principal

    func toggleGroupByYear() {
        groupByYear.toggle()
        scheduleSave()
    }

    func toggleYear(_ year: Int) {
        if expandedYears.contains(year) {
            expandedYears.remove(year)
        } else {
            expandedYears.insert(year)
        }
    }

    // MARK: - Borrado

    /// Borra las fotos. iOS muestra su propia confirmación y las deja 30 días en
    /// "Eliminado recientemente". Devuelve cuántas se borraron (0 si se canceló).
    func delete(_ list: [Photo]) async -> Int {
        guard !list.isEmpty else { return 0 }
        let assets = list.map(\.asset) as NSArray
        do {
            try await PHPhotoLibrary.shared().performChanges {
                PHAssetChangeRequest.deleteAssets(assets)
            }
        } catch {
            return 0
        }
        let ids = Set(list.map(\.id))
        for id in ids { marks[id] = nil }
        apply(photos.filter { !ids.contains($0.id) })
        scheduleSave()
        return ids.count
    }

    // MARK: - Guardado

    func saveNow() {
        saveTask?.cancel()
        persist()
    }

    private func scheduleSave() {
        saveTask?.cancel()
        saveTask = Task { [weak self] in
            try? await Task.sleep(for: .milliseconds(400))
            guard !Task.isCancelled else { return }
            self?.persist()
        }
    }

    private func persist() {
        defaults.set(marks.filter { $0.value }.map(\.key), forKey: Keys.delete)
        defaults.set(marks.filter { !$0.value }.map(\.key), forKey: Keys.keep)
        defaults.set(reviewCounts, forKey: Keys.reviews)
        defaults.set(Array(completedMonths), forKey: Keys.completed)
        defaults.set(groupByYear, forKey: Keys.groupByYear)
    }

    private enum Keys {
        static let delete = "borrar"
        static let keep = "conservar"
        static let reviews = "revisiones"
        static let completed = "completados"
        static let groupByYear = "agruparPorAnio"
    }
}
