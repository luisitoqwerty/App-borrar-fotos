import SwiftUI

/// Listado de las fotos ya revisadas del grupo. Las marcadas para borrar llevan el check
/// en la esquina superior; tocar una foto pone o quita el check. Desde aquí se puede
/// volver a la revisión o borrar las marcadas.
struct ReviewGridView: View {
    @Environment(PhotoStore.self) private var store
    let groupId: String
    let onContinue: () -> Void
    let onDeleted: (Int) -> Void

    @State private var onlyMarked = false
    @State private var deleting = false

    private let columns = Array(repeating: GridItem(.flexible(), spacing: 6), count: 3)

    var body: some View {
        let all = store.photos(of: groupId)
        let reviewed = all.filter { store.marks[$0.id] != nil }
        let toDelete = reviewed.filter { store.marks[$0.id] == true }
        let pending = all.count - reviewed.count
        let shown = onlyMarked ? toDelete : reviewed

        VStack(alignment: .leading, spacing: 10) {
            Text("\(toDelete.count) de \(reviewed.count) marcadas para borrar")
                .font(.title3.bold())
            Text("Toca una foto para poner o quitar el check.")
                .font(.subheadline)
                .foregroundStyle(.secondary)

            Picker("Filtro", selection: $onlyMarked) {
                Text("Revisadas (\(reviewed.count))").tag(false)
                Text("Para borrar (\(toDelete.count))").tag(true)
            }
            .pickerStyle(.segmented)

            if shown.isEmpty {
                Text(reviewed.isEmpty ? "Aún no has revisado fotos aquí." : "No hay fotos marcadas para borrar.")
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView {
                    LazyVGrid(columns: columns, spacing: 6) {
                        ForEach(shown) { photo in
                            GridCell(photo: photo, checked: store.marks[photo.id] == true)
                                .onTapGesture { store.toggle(photo) }
                        }
                    }
                }
            }

            if pending > 0 {
                Button(action: onContinue) {
                    Text("Continuar revisión · \(pending) pendientes")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.bordered)
                .controlSize(.large)
            }

            Button {
                Task {
                    deleting = true
                    let deleted = await store.delete(toDelete)
                    deleting = false
                    if deleted > 0 { onDeleted(deleted) }
                }
            } label: {
                Text("Borrar \(toDelete.count) fotos")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .tint(Color.deleteRed)
            .controlSize(.large)
            .disabled(toDelete.isEmpty || deleting)
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
        .background(Color.appBackground.ignoresSafeArea())
        .navigationTitle(store.title(of: groupId))
        .navigationBarTitleDisplayMode(.inline)
    }
}

private struct GridCell: View {
    let photo: Photo
    let checked: Bool

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: 10, style: .continuous)
        Color.clear
            .aspectRatio(1, contentMode: .fit)
            .overlay {
                AssetImage(asset: photo.asset, targetSize: CGSize(width: 130, height: 130))
            }
            .clipShape(shape)
            .overlay {
                if checked { shape.stroke(Color.deleteRed, lineWidth: 3) }
            }
            .scaleEffect(checked ? 0.92 : 1)
            .overlay(alignment: .topTrailing) {
                CheckMark(checked: checked).padding(6)
            }
            .animation(.snappy, value: checked)
            .contentShape(Rectangle())
    }
}

/// Círculo de la esquina: con check (rojo) = se borrará; vacío = se conserva.
private struct CheckMark: View {
    let checked: Bool

    var body: some View {
        ZStack {
            Circle().fill(checked ? Color.deleteRed : Color.black.opacity(0.3))
            Circle().stroke(Color.white, lineWidth: 2)
            if checked {
                Image(systemName: "checkmark")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(.white)
            }
        }
        .frame(width: 26, height: 26)
        .accessibilityLabel(checked ? "Marcada para borrar" : "Se conserva")
    }
}
