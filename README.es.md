<p align="center">
  <img src="design/icono-app/play_store_512.png" width="120" alt="Ícono de TeLoAnoto">
</p>

<h1 align="center">TeLoAnoto</h1>

<p align="center">
  <b>Notas en pixel art para Android: recordatorios, listas, y un diario y contraseñas cifrados con el NIP de tu teléfono. Siempre sin internet.</b><br>
  <a href="README.md">Read in English</a>
</p>

<p align="center">
  <img src="docs/screenshots/notes.jpg" width="200" alt="Notas">
  <img src="docs/screenshots/tasks.jpg" width="200" alt="Lista de tareas">
  <img src="docs/screenshots/widget.jpg" width="200" alt="Widgets de inicio">
</p>

TeLoAnoto junta en un solo lugar todos los tipos de nota que necesito, cada uno con su propio fondo: una nota adhesiva, un pergamino, una agenda, un ticket, una libreta de piel y una caja fuerte. Está hecha de forma nativa en Kotlin y Jetpack Compose, y comparte el estilo pixel art de LeemosTodos, mi lector de documentos.

<p align="center">
  <img src="docs/backgrounds.png" width="800" alt="Los seis fondos de nota, de día y de noche">
</p>

## Funciones

**Seis tipos de nota**

| Tipo | Qué hace |
|---|---|
| Nota libre | Texto para lo que sea |
| Recordatorio | Avisa a la hora que elijas, una vez o cada día, semana o mes |
| Tareas | Pendientes con fecha de entrega y aviso opcional antes de cada una |
| Lista de compras | Productos que vas marcando, con su avance |
| Diario | Una página por día con calendario. Cifrado |
| Contraseñas | Sitio, usuario y contraseña, con generador. Cifradas |

**Seguridad**
- El diario y las contraseñas se cifran con AES-256-GCM y solo se abren con el NIP, patrón o contraseña del teléfono.
- Se vuelven a bloquear en cuanto sales de la app y no aparecen en capturas ni grabaciones de pantalla.
- Las contraseñas copiadas no se ven en la vista previa del portapapeles y se borran después de un rato.
- Respaldo cifrado en un archivo, con tu propia contraseña, para pasar tus notas a otro teléfono.
- Sin permiso de internet.

**Uso diario**
- Posponer recordatorios desde la notificación: 10 minutos, 1 hora o mañana.
- Fijar hasta 4 notas, filtrar por tipo y buscar sin distinguir acentos.
- Papelera que guarda las notas eliminadas 30 días (las protegidas siguen cifradas ahí).
- Guardar texto o enlaces de otras apps con el menú Compartir de Android.
- Exportar a .txt, excepto las contraseñas.
- Widget de inicio con la nota que elijas; las listas se marcan ahí mismo.

**Interfaz**
- 7 idiomas: español, inglés, alemán, francés, italiano, chino y japonés.
- 36 íconos pixel art dibujados en cuadrículas de 16×16 y convertidos a vectores de Compose.
- Paletas clara ("papel") y oscura ("noche"), tamaño de letra ajustable, 6 fuentes y la opción de importar las tuyas.

<p align="center">
  <img src="docs/startup.gif" width="200" alt="Animación de inicio">
</p>

## Por dentro

Algunas de las partes que más disfruté construir:

- **El NIP es parte del cifrado, no una pantalla delante de los datos.** Cada nota protegida tiene una llave maestra en el Android Keystore que el sistema se niega a usar si no se acaba de confirmar el NIP. Esa llave protege a una segunda, la que cifra el contenido, que solo está en memoria mientras la nota está abierta; así el autoguardado no pide el NIP a cada rato. El id de la nota también se autentica, para que nadie pueda intercambiar contenidos dentro de la base de datos.
- **Respaldos que abren en otro teléfono.** Las llaves del Keystore no pueden salir del dispositivo, así que el respaldo obtiene la suya de una contraseña con PBKDF2 (600,000 iteraciones). Al restaurar solo se agrega lo que falta, todo o nada, y las notas protegidas reciben llaves nuevas en el teléfono nuevo.
- **Fondos hechos con código.** Las seis hojas se dibujan celda por celda en lugar de ser imágenes, así los marcos, anillos y remaches conservan sus proporciones en cualquier tamaño. Cada una se pinta una sola vez en un bitmap pequeño y se escala, para que escribir siga siendo fluido.
- **Una sola alarma por nota.** Repeticiones, avisos pospuestos y fechas de entrega se resuelven en lo que toque primero. Un aviso mensual del día 31 vuelve al 31 después de un mes corto, y la hora se mantiene con los cambios de horario.
- **Guardados que no se pierden ni reviven notas.** Las escrituras pasan por una cola que sobrevive a las pantallas, en orden, y el autoguardado solo actualiza, así que uno tardío no puede revivir una nota eliminada.
- **Base de datos Room con migraciones**, para que las funciones nuevas nunca borren las notas que ya existen.
- **Un widget de inicio interactivo** con Jetpack Glance. Las notas protegidas no se ofrecen, porque un widget no puede pedir el NIP.

## Tecnologías

- Kotlin 2.2, Jetpack Compose (Material 3), Navigation Compose
- Corrutinas y Flow, ViewModels, inyección de dependencias manual
- Room 2.8 (KSP)
- Android Keystore, BiometricPrompt (credencial del dispositivo), `javax.crypto`
- AlarmManager y notificaciones con acciones
- Jetpack Glance 1.1 (widget de inicio), Core SplashScreen
- Android Gradle Plugin 9, `minSdk` 26, `targetSdk` 36

Sin bibliotecas de terceros más allá de AndroidX y las propias de Kotlin.

## Estructura del proyecto

```
app/src/main/java/dev/edgardeleonortega/teloanoto/
├── data/
│   ├── local/       # Base de datos Room
│   ├── security/    # Cifrado con Keystore, portapapeles
│   ├── backup/      # Formato del respaldo cifrado
│   ├── reminders/   # Alarmas y notificaciones
│   └── export/  settings/
├── domain/          # Tipos de nota, formato de listas, repeticiones, generador de contraseñas
├── i18n/            # Cambio de idioma dentro de la app
├── share/           # "Compartir" desde otras apps
├── widget/          # Widget de inicio (Glance)
└── ui/              # Pantallas en Compose
    ├── notes/  editor/  trash/  backup/  settings/
    ├── common/      # Fondos pixel art y componentes compartidos
    └── theme/  icons/  main/  navigation/
```

## Compilar

1. Clona el repositorio y ábrelo en una versión reciente de Android Studio (AGP 9 necesita JDK 17 o más nuevo).
2. Deja que Gradle sincronice y ejecuta la configuración `app` en un teléfono o emulador con Android 8.0 o más nuevo.

`./gradlew test` ejecuta las pruebas unitarias: formato de listas, repeticiones, calendario del diario, generador de contraseñas y fondos.

## Permisos

- **Notificaciones y alarmas exactas:** para los recordatorios. Los dos son opcionales.
- **Ejecutarse al encender:** las alarmas se pierden al reiniciar el teléfono, así que se vuelven a programar.
- **Biometría:** hace falta para mostrar la pantalla de NIP de Android. La app nunca ve el NIP.
- **Ocultar superposiciones:** evita que otras apps dibujen encima de las notas protegidas.
- **Almacenamiento:** solo en Android 8 y 9, para exportar archivos .txt.

Glance suma los que usa WorkManager para actualizar el widget. Ninguno es acceso a internet.

TeLoAnoto no tiene anuncios, analíticas ni cuentas. Desinstalar la app o quitar el bloqueo de pantalla borra las llaves de cifrado, así que conviene tener un respaldo si usas notas protegidas.

## Descarga

Muy pronto en Google Play.

## Créditos

- Fuentes Anta, Pixelify Sans, Silkscreen, VT323 y Jacquard 12: SIL Open Font License (ver `app/src/main/assets/licenses/`)

## Licencia

Copyright 2026 Edgar De León Ortega.
Publicado bajo la [licencia Apache 2.0](LICENSE).

## Autor

**Edgar De León Ortega**: [github.com/degar098](https://github.com/degar098)
