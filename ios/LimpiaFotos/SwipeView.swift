import SwiftUI

/// Revisión tipo Tinder:
///  - deslizar a la IZQUIERDA = borrar (marcar)
///  - deslizar a la DERECHA  = conservar
/// El progreso se guarda en cada foto. Al terminar se abre el listado con los checks.
struct SwipeView: View {
    @Environment(PhotoStore.self) private var store
    let groupId: String
    let onOpenGrid: () -> Void

    @State private var offset: CGFloat = 0
    @State private var cardWidth: CGFloat = 320
    @State private var busy = false
    @State private var decidedHere = false
    @State private var askReset = false

    /// Basta con deslizar el 20 % del ancho para decidir.
    private var threshold: CGFloat { cardWidth * 0.2 }

    var body: some View {
        let all = store.photos(of: groupId)
        let queue = all.filter { store.marks[$0.id] == nil }
        let reviewed = all.count - queue.count
        let canGoBack = store.canStepBack(groupId)

        VStack(spacing: 14) {
            ProgressView(value: Double(reviewed), total: Double(max(all.count, 1)))
                .tint(.primary)
                .animation(.easeOut, value: reviewed)

            GeometryReader { geo in
                ZStack {
                    if let top = queue.first {
                        // Foto siguiente, visible detrás de la actual
                        if queue.count > 1 {
                            AssetImage(asset: queue[1].asset, targetSize: geo.size)
                                .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                                .scaleEffect(0.92)
                        }
                        card(for: top, size: geo.size)
                            .id(top.id)
                    } else {
                        finishedPanel(total: all.count, canGoBack: canGoBack)
                    }
                }
                .frame(width: geo.size.width, height: geo.size.height)
                .onAppear { cardWidth = geo.size.width }
                .onChange(of: geo.size.width) { _, width in cardWidth = width }
            }

            if let top = queue.first {
                controls(top: top, canGoBack: canGoBack)
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
        .background(Color.appBackground.ignoresSafeArea())
        .navigationTitle(store.title(of: groupId))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Text("\(reviewed)/\(all.count)")
                    .monospacedDigit()
                    .foregroundStyle(.secondary)
            }
        }
        .onChange(of: queue.isEmpty) { _, empty in
            // Al terminar la última foto, abrir el listado con los checks.
            guard empty, decidedHere else { return }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) {
                let stillDone = store.photos(of: groupId).allSatisfy { store.marks[$0.id] != nil }
                if stillDone { onOpenGrid() }
            }
        }
        .alert("¿Revisar de nuevo?", isPresented: $askReset) {
            Button("Empezar de nuevo", role: .destructive) { store.resetGroup(groupId) }
            Button("Cancelar", role: .cancel) {}
        } message: {
            Text("Se quitarán las decisiones de \(store.title(of: groupId)) para empezar otra vez. Tus fotos no se borran.")
        }
    }

    // MARK: - Carta

    private func card(for photo: Photo, size: CGSize) -> some View {
        AssetImage(asset: photo.asset, targetSize: size)
            .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
            .overlay(alignment: .bottomLeading) {
                Text(Formatters.photoDate.string(from: photo.date))
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(Color.black.opacity(0.45), in: RoundedRectangle(cornerRadius: 8))
                    .padding(16)
            }
            .overlay(alignment: .topLeading) {
                swipeLabel("BORRAR", color: .deleteRed)
                    .opacity(labelOpacity(-offset))
                    .padding(20)
            }
            .overlay(alignment: .topTrailing) {
                swipeLabel("CONSERVAR", color: .keepGreen)
                    .opacity(labelOpacity(offset))
                    .padding(20)
            }
            .offset(x: offset)
            .rotationEffect(.degrees(Double(offset / max(cardWidth, 1)) * 12))
            .gesture(
                DragGesture()
                    .onChanged { value in
                        if !busy { offset = value.translation.width }
                    }
                    .onEnded { _ in
                        guard !busy else { return }
                        if offset > threshold {
                            swipe(photo, delete: false)
                        } else if offset < -threshold {
                            swipe(photo, delete: true)
                        } else {
                            withAnimation(.spring(response: 0.35, dampingFraction: 0.7)) { offset = 0 }
                        }
                    }
            )
    }

    private func labelOpacity(_ value: CGFloat) -> Double {
        Double(min(max(value / threshold, 0), 1))
    }

    private func swipeLabel(_ text: String, color: Color) -> some View {
        Text(text)
            .font(.title2.weight(.heavy))
            .foregroundStyle(.white)
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(color, in: RoundedRectangle(cornerRadius: 8))
    }

    // MARK: - Acciones

    /// Anima la carta fuera de la pantalla y registra la decisión.
    private func swipe(_ photo: Photo, delete: Bool) {
        guard !busy else { return }
        busy = true
        withAnimation(.easeIn(duration: 0.2)) {
            offset = (delete ? -1 : 1) * cardWidth * 1.6
        } completion: {
            var transaction = Transaction()
            transaction.disablesAnimations = true
            withTransaction(transaction) {
                store.decide(photo, delete: delete)
                offset = 0
            }
            decidedHere = true
            busy = false
        }
    }

    /// Foto anterior: vuelve a entrar desde el lado al que se había deslizado.
    private func previous() {
        guard !busy, let result = store.stepBack(groupId) else { return }
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) {
            offset = (result.wasDelete ? -1 : 1) * cardWidth * 1.6
        }
        DispatchQueue.main.async {
            withAnimation(.spring(response: 0.4, dampingFraction: 0.8)) { offset = 0 }
        }
    }

    // MARK: - Botones

    private func controls(top: Photo, canGoBack: Bool) -> some View {
        HStack {
            Spacer()
            circleButton("xmark", color: .deleteRed, label: "Borrar") { swipe(top, delete: true) }
            Spacer()
            smallButton("arrow.uturn.backward", label: "Anterior", enabled: canGoBack && !busy) { previous() }
            Spacer()
            smallButton("square.grid.2x2", label: "Listado", enabled: true) { onOpenGrid() }
            Spacer()
            circleButton("checkmark", color: .keepGreen, label: "Conservar") { swipe(top, delete: false) }
            Spacer()
        }
    }

    private func circleButton(
        _ systemImage: String,
        color: Color,
        label: String,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.system(size: 28, weight: .bold))
                .foregroundStyle(.white)
                .frame(width: 72, height: 72)
                .background(color, in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }

    private func smallButton(
        _ systemImage: String,
        label: String,
        enabled: Bool,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            VStack(spacing: 4) {
                Image(systemName: systemImage)
                    .font(.system(size: 20, weight: .semibold))
                    .frame(width: 52, height: 52)
                    .background(Color(uiColor: .tertiarySystemFill), in: Circle())
                Text(label)
                    .font(.caption)
            }
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.4)
    }

    // MARK: - Grupo terminado

    private func finishedPanel(total: Int, canGoBack: Bool) -> some View {
        VStack(spacing: 14) {
            Image(systemName: "checkmark.circle.fill")
                .font(.system(size: 64))
                .foregroundStyle(Color.keepGreen)
            Text(total == 0 ? "No hay fotos aquí" : "Revisión completada")
                .font(.title2.weight(.semibold))
            if store.isMonth(groupId) {
                let count = store.reviewCounts[groupId] ?? 0
                Text("Revisado \(count) \(count == 1 ? "vez" : "veces")")
                    .foregroundStyle(.secondary)
            }
            if total > 0 {
                let toDelete = store.progress(of: store.photos(of: groupId)).toDelete
                Text("\(toDelete) fotos marcadas para borrar")
                Button("Ver listado", action: onOpenGrid)
                    .buttonStyle(.borderedProminent)
                    .tint(Color.keepGreen)
                Button("Revisar de nuevo") { askReset = true }
                    .buttonStyle(.bordered)
            }
            if canGoBack {
                Button("Foto anterior") { previous() }
            }
        }
        .multilineTextAlignment(.center)
        .padding(24)
    }
}
