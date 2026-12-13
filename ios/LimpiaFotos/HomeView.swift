import SwiftUI

/// Pantalla principal: Recientes arriba y las fotos agrupadas por año o por mes.
struct HomeView: View {
    @Environment(PhotoStore.self) private var store
    let onOpen: (String) -> Void

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 12) {
                Text("Limpia Fotos")
                    .font(.largeTitle.bold())

                if store.isLimited {
                    Text("Solo ves las fotos que elegiste. Para verlas todas, cambia el acceso en Ajustes › Limpia Fotos › Fotos.")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }

                SectionTitle(text: "Recientes")
                RecentCard()
                    .contentShape(Rectangle())
                    .onTapGesture { onOpen(recentGroupId) }

                HStack {
                    SectionTitle(text: store.groupByYear ? "Por año" : "Por mes")
                    Spacer()
                    GroupToggle(selected: store.groupByYear) {
                        withAnimation(.snappy) { store.toggleGroupByYear() }
                    }
                }

                if store.loaded && store.months.isEmpty {
                    Text("No se han encontrado fotos.")
                        .foregroundStyle(.secondary)
                }

                if store.groupByYear {
                    ForEach(store.years) { year in
                        YearStackView(year: year, onOpen: onOpen)
                            .transition(.opacity)
                    }
                } else {
                    ForEach(store.months) { month in
                        MonthCard(month: month)
                            .contentShape(Rectangle())
                            .onTapGesture { onOpen(month.id) }
                            .transition(.opacity)
                    }
                }
            }
            .padding(16)
        }
        .background(Color.appBackground.ignoresSafeArea())
        .toolbar(.hidden, for: .navigationBar)
    }
}

private struct SectionTitle: View {
    let text: String
    var body: some View {
        Text(text.uppercased())
            .font(.footnote.weight(.semibold))
            .foregroundStyle(.secondary)
            .padding(.top, 8)
    }
}

private struct GroupToggle: View {
    let selected: Bool
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Label("Agrupar por año", systemImage: selected ? "checkmark" : "square.stack")
                .font(.subheadline.weight(.medium))
                .padding(.horizontal, 12)
                .padding(.vertical, 7)
                .background(Capsule().fill(selected ? Color.primary.opacity(0.14) : Color.clear))
                .overlay(Capsule().stroke(Color.secondary.opacity(0.4), lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}

private struct RecentCard: View {
    @Environment(PhotoStore.self) private var store

    var body: some View {
        let recent = store.recent
        let progress = store.progress(of: recent)
        VStack(alignment: .leading, spacing: 12) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(recent.prefix(10)) { photo in
                        AssetImage(asset: photo.asset, targetSize: CGSize(width: 72, height: 72))
                            .frame(width: 72, height: 72)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }
            }
            Text("Últimas \(recent.count) fotos · \(progress.decided) revisadas")
                .font(.subheadline)
            ProgressRow(progress: progress)
        }
        .padding(16)
        .background(Color.cardBackground, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}

/// Tarjeta de un mes: portada, progreso en porcentaje, completado y contador de revisiones.
struct MonthCard: View {
    @Environment(PhotoStore.self) private var store
    let month: MonthGroup

    /// Alto fijo: lo usa la animación del mazo de cada año.
    static let height: CGFloat = 96

    var body: some View {
        let progress = store.progress(of: month.photos)
        let reviews = store.reviewCounts[month.id] ?? 0
        HStack(spacing: 14) {
            AssetImage(asset: month.photos[0].asset, targetSize: CGSize(width: 60, height: 60))
                .frame(width: 60, height: 60)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 6) {
                    Text(month.title)
                        .font(.headline)
                        .lineLimit(1)
                    if progress.completed {
                        Image(systemName: "checkmark.circle.fill")
                            .foregroundStyle(Color.keepGreen)
                            .accessibilityLabel("Completado")
                    }
                }
                Text(subtitle(progress))
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                ProgressRow(progress: progress)
                    .padding(.top, 4)
            }

            ReviewBadge(count: reviews)
        }
        .padding(12)
        .frame(maxWidth: .infinity)
        .frame(height: Self.height)
        .background(Color.cardBackground, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }

    private func subtitle(_ progress: ReviewProgress) -> String {
        var text = "\(progress.total) fotos"
        if progress.completed { text += " · Completado" }
        if progress.toDelete > 0 { text += " · \(progress.toDelete) por borrar" }
        return text
    }
}

/// Barra de progreso con el porcentaje revisado.
struct ProgressRow: View {
    let progress: ReviewProgress

    var body: some View {
        HStack(spacing: 10) {
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(Color.secondary.opacity(0.25))
                    Capsule()
                        .fill(progress.completed ? Color.keepGreen : Color.primary)
                        .frame(width: geo.size.width * progress.fraction)
                }
            }
            .frame(height: 6)
            Text("\(progress.percent)%")
                .font(.caption.weight(.semibold))
                .monospacedDigit()
        }
    }
}

/// Número de veces que se ha completado la revisión del mes.
struct ReviewBadge: View {
    let count: Int

    var body: some View {
        let color = count > 0 ? Color.primary : Color.secondary
        VStack(spacing: 2) {
            Text(String(count))
                .font(.subheadline.bold())
                .monospacedDigit()
                .foregroundStyle(color)
                .frame(width: 34, height: 34)
                .overlay(Circle().stroke(color, lineWidth: 1.5))
            Text(count == 1 ? "revisión" : "revisiones")
                .font(.caption2)
                .foregroundStyle(.secondary)
                .lineLimit(1)
        }
        .frame(width: 64)
        .accessibilityElement(children: .combine)
    }
}
