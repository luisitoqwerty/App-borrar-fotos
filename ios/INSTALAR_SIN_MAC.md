# Instalar Limpia Fotos en el iPhone sin tener Mac

GitHub compila la app en uno de sus Mac en la nube y tú la instalas desde Windows con Sideloadly.
Todo es gratis. Tiempo la primera vez: unos 30–40 minutos.

---

## Parte 1 · Subir el proyecto a GitHub (una sola vez)

1. Crea una cuenta en **https://github.com** (gratis).
2. Descarga e instala **GitHub Desktop**: **https://desktop.github.com** e inicia sesión con tu cuenta.
3. En GitHub Desktop: **File › Add local repository…** y elige la carpeta
   `Escritorio\App borrar fotos`.
4. Te dirá que no es un repositorio: pulsa **create a repository** (crear repositorio).
   - Nombre: `limpia-fotos`.
   - En *Git ignore* y *License* deja **None** (el proyecto ya trae su `.gitignore`).
   - Pulsa **Create repository**.
5. Arriba pulsa **Publish repository**. Puedes dejarlo **privado** (marcado *Keep this code private*).

Al publicarlo, GitHub empieza a compilar la app solo.

## Parte 2 · Descargar la app compilada (.ipa)

1. Entra en **https://github.com** › tu repositorio `limpia-fotos` › pestaña **Actions**.
2. Verás la ejecución **"Compilar app de iPhone"**. Tarda unos 5–10 minutos.
   - ✅ verde: terminó bien.
   - ❌ roja: hubo un error. Abre la ejecución, copia el texto del error (las líneas con `error:`)
     y pásaselo a Claude para corregirlo.
3. Abre la ejecución verde, baja hasta **Artifacts** y descarga **LimpiaFotos-ipa**.
4. Es un `.zip`: descomprímelo y tendrás **LimpiaFotos.ipa**.

> Si quieres volver a compilar sin cambiar nada: Actions › "Compilar app de iPhone" › **Run workflow**.

## Parte 3 · Instalarla en el iPhone desde Windows

1. Instala **Sideloadly** desde su web oficial: **https://sideloadly.io**
2. Instala **iTunes** e **iCloud** con los enlaces de descarga directa que da la propia web de
   Sideloadly (en sus requisitos para Windows). **No** uses las versiones de la Microsoft Store:
   Sideloadly no funciona con esas. Si ya las tienes de la Store, desinstálalas antes.
3. Conecta el iPhone por cable, desbloquéalo y pulsa **Confiar** en este ordenador.
4. Abre Sideloadly:
   - Arrastra **LimpiaFotos.ipa** a la ventana.
   - Escribe tu **Apple ID** (se recomienda una cuenta de Apple secundaria solo para esto).
   - Pulsa **Start** y escribe la contraseña o el código si lo pide.
5. En el iPhone:
   - **Ajustes › Privacidad y seguridad › Modo de desarrollador** → actívalo y reinicia el iPhone.
   - **Ajustes › General › VPN y gestión de dispositivos** → toca tu Apple ID → **Confiar**.
6. Abre **Limpia Fotos** y elige **Permitir acceso completo** a las fotos.

## Cada 7 días

Con un Apple ID gratuito la app deja de abrir a los 7 días. Para renovarla, conecta el iPhone y
repite el paso 4 de la Parte 3 con el mismo `.ipa` (tus decisiones y progreso se conservan).
Sideloadly también tiene una opción de renovación automática si dejas el PC y el iPhone en la
misma red Wi‑Fi.

## Cuando haya cambios en la app

Abre GitHub Desktop, escribe un resumen abajo a la izquierda, pulsa **Commit to main** y luego
**Push origin**. GitHub compila de nuevo y repites la Parte 2 y el paso 4 de la Parte 3.
