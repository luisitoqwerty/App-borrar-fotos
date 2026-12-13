import SwiftUI
import UIKit

@main
struct LimpiaFotosApp: App {
    @State private var store = PhotoStore()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(store)
        }
    }
}

/// Pide permiso a Fotos y navega: principal → revisión con swipe → listado con checks.
struct RootView: View {
    @Environment(PhotoStore.self) private var store
    @Environment(\.scenePhase) private var scenePhase
    @State private var path: [Route] = []
    @State private var banner: String?

    var body: some View {
        Group {
            if store.isAuthorized {
                NavigationStack(path: $path) {
                    HomeView(onOpen: { path.append(.swipe($0)) })
                        .navigationDestination(for: Route.self) { route in
                            switch route {
                            case .swipe(let id):
                                SwipeView(groupId: id, onOpenGrid: { path.append(.grid(id)) })
                            case .grid(let id):
                                ReviewGridView(
                                    groupId: id,
                                    onContinue: { path.removeLast() },
                                    onDeleted: { count in
                                        path.removeAll()
                                        showBanner("\(count) fotos borradas")
                                    }
                                )
                            }
                        }
                }
                .task { await store.load() }
            } else {
                PermissionView()
            }
        }
        .overlay(alignment: .bottom) {
            if let banner {
                Text(banner)
                    .font(.subheadline.weight(.semibold))
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .background(.regularMaterial, in: Capsule())
                    .padding(.bottom, 24)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .onChange(of: scenePhase) { _, phase in
            switch phase {
            case .active:
                // Al volver a la app, recoger fotos nuevas o borradas desde Fotos.
                store.refreshAuthorization()
                Task { await store.load() }
            case .background:
                // Guardar el progreso al salir de la app.
                store.saveNow()
            default:
                break
            }
        }
    }

    private func showBanner(_ text: String) {
        withAnimation { banner = text }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.5) {
            withAnimation { banner = nil }
        }
    }
}

private struct PermissionView: View {
    @Environment(PhotoStore.self) private var store

    var body: some View {
        VStack(spacing: 16) {
            Text("Limpia Fotos")
                .font(.largeTitle.bold())
            Text("Necesito acceso a tus fotos para mostrarlas y poder borrar las que no quieras.")
                .multilineTextAlignment(.center)
                .foregroundStyle(.secondary)
            if store.authorization == .notDetermined {
                Button("Dar permiso") {
                    Task { await store.requestAccess() }
                }
                .buttonStyle(.borderedProminent)
                .tint(Color.keepGreen)
            } else {
                Text("El acceso está desactivado. Actívalo en Ajustes › Limpia Fotos › Fotos.")
                    .font(.footnote)
                    .multilineTextAlignment(.center)
                Button("Abrir Ajustes") {
                    if let url = URL(string: UIApplication.openSettingsURLString) {
                        UIApplication.shared.open(url)
                    }
                }
                .buttonStyle(.borderedProminent)
                .tint(Color.keepGreen)
            }
        }
        .padding(32)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.appBackground.ignoresSafeArea())
    }
}
