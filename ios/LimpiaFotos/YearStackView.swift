import Photos
import SwiftUI

/// Un año como un mazo de tarjetas. Cerrado, los meses quedan apilados debajo de la tarjeta
/// del año (se asoman por abajo). Al desplegarlo, cada mes se desliza hacia su sitio, uno
/// detrás de otro, como si se repartieran las cartas; al agruparlo vuelven a apilarse.
struct YearStackView: View {
    @Environment(PhotoStore.self) private var store
    let year: YearGroup
    let onOpen: (String) -> Void

    private let headerHeight: CGFloat = 172
    private let peek: CGFloat = 10
    private let gap: CGFloat = 12

    var body: some View {
        let expanded = store.expandedYears.contains(year.year)
        let count = year.months.count
        let cardHeight = MonthCard.height
        let collapsedHeight = headerHeight + peek * CGFloat(min(count, 2))
        let expandedHeight = headerHeight + CGFloat(count) * (cardHeight + gap)

        ZStack(alignment: .top) {
            ForEach(Array(year.months.enumerated()), id: \.element.id) { index, month in
                let depth = CGFloat(min(index, 1) + 1)
                MonthCard(month: month)
                    .shadow(color: .black.opacity(0.08), radius: 6, y: 2)
                    .scaleEffect(expanded ? 1 : 1 - 0.05 * depth, anchor: .bottom)
                    .opacity(expanded ? 1 : stackedOpacity(index))
                    .offset(y: expanded
                        ? headerHeight + gap + CGFloat(index) * (cardHeight + gap)
                        : headerHeight - cardHeight + peek * depth)
                    .zIndex(-Double(index))
                    // Al desplegar salen en orden; al agrupar vuelven empezando por la última.
                    .animation(
                        .spring(response: 0.5, dampingFraction: 0.82)
                            .delay(expanded ? Double(index) * 0.04 : Double(count - 1 - index) * 0.025),
                        value: expanded
                    )
                    .contentShape(Rectangle())
                    .onTapGesture {
                        // Cerrado, tocar lo que asoma del mazo lo despliega.
                        if expanded { onOpen(month.id) } else { toggle() }
                    }
            }

            YearHeader(year: year, expanded: expanded, onToggle: toggle, onReview: { onOpen(year.id) })
                .frame(height: headerHeight)
                .shadow(color: .black.opacity(0.08), radius: 6, y: 2)
                .zIndex(1)
        }
        .frame(maxWidth: .infinity)
        .frame(height: expanded ? expandedHeight : collapsedHeight, alignment: .top)
        .animation(.spring(response: 0.5, dampingFraction: 0.85), value: expanded)
    }

    private func stackedOpacity(_ index: Int) -> Double {
        switch index {
        case 0: return 0.75
        case 1: return 0.5
        default: return 0
        }
    }

    private func toggle() {
        store.toggleYear(year.year)
    }
}

private struct YearHeader: View {
    @Environment(PhotoStore.self) private var store
    let year: YearGroup
    let expanded: Bool
    let onToggle: () -> Void
    let onReview: () -> Void

    var body: some View {
        let progress = store.progress(of: year.months.flatMap(\.photos))
        let done = year.months.filter { month in
            month.photos.allSatisfy { store.marks[$0.id] != nil }
        }.count

        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 16) {
                CoverFan(assets: year.months.prefix(3).map { $0.photos[0].asset })
                VStack(alignment: .leading, spacing: 2) {
                    Text(String(year.year))
                        .font(.title2.bold())
                    Text("\(year.months.count) meses · \(year.photoCount) fotos")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Text("\(done) de \(year.months.count) meses completados")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Image(systemName: "chevron.down")
                    .font(.headline)
                    .rotationEffect(.degrees(expanded ? 180 : 0))
                    .animation(.snappy, value: expanded)
                    .accessibilityLabel(expanded ? "Agrupar" : "Desplegar")
            }
            ProgressRow(progress: progress)
            HStack {
                Button(expanded ? "Agrupar meses" : "Desplegar meses", action: onToggle)
                Spacer()
                Button("Revisar año", action: onReview)
            }
            .font(.subheadline.weight(.medium))
            .buttonStyle(.borderless)
        }
        .padding(16)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .background(Color.cardBackground, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .contentShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
        .onTapGesture(perform: onToggle)
    }
}

/// Hasta 3 portadas de meses en abanico.
private struct CoverFan: View {
    let assets: [PHAsset]
    private let angles: [Double] = [0, -12, 12]

    var body: some View {
        ZStack {
            // Se dibujan de atrás hacia delante: la primera portada queda encima.
            ForEach(Array(assets.enumerated().reversed()), id: \.offset) { index, asset in
                AssetImage(asset: asset, targetSize: CGSize(width: 46, height: 46))
                    .frame(width: 46, height: 46)
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .stroke(Color.cardBackground, lineWidth: 2)
                    )
                    .rotationEffect(.degrees(angles[index]))
            }
        }
        .frame(width: 64, height: 64)
    }
}
