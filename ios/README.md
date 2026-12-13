# Limpia Fotos para iPhone

Versión para iOS (SwiftUI + PhotoKit) con las mismas funciones que la de Android.

## Qué necesitas

- Un **Mac** con **Xcode 16 o posterior** (Apple solo permite compilar apps de iPhone en macOS).
- Un iPhone con **iOS 17 o posterior** y su cable.
- Una cuenta de Apple (gratis). Con la cuenta gratuita la app caduca a los 7 días y hay que volver
  a instalarla desde Xcode; con el Apple Developer Program (99 USD/año) dura un año.

## Instalarla en tu iPhone

1. Copia la carpeta `ios` al Mac y abre `LimpiaFotos.xcodeproj`.
2. En Xcode: clic en el proyecto **LimpiaFotos** › pestaña **Signing & Capabilities** ›
   en **Team** elige tu cuenta de Apple (añádela en Xcode › Settings › Accounts si no aparece).
3. Si Xcode dice que el identificador ya está en uso, cambia **Bundle Identifier**
   (por ejemplo `com.tunombre.limpiafotos`).
4. Conecta el iPhone, elígelo arriba como destino y pulsa **▶ Run**.
5. La primera vez, en el iPhone: **Ajustes › General › VPN y gestión de dispositivos** ›
   confía en tu cuenta de desarrollador. Si lo pide, activa también
   **Ajustes › Privacidad y seguridad › Modo de desarrollador**.

## Notas

- Al dar permiso elige **Permitir acceso completo**; con acceso limitado solo verás las fotos elegidas.
- Las fotos borradas van a **Fotos › Eliminado recientemente** durante 30 días.
- El progreso se guarda en el teléfono y se mantiene al cerrar la app.
