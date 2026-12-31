# DevFeed

DevFeed es una aplicación Android escrita en Kotlin para descubrir artículos de tecnología, programación y ciencia. Reúne en una sola lista tres APIs públicas que no necesitan clave.

- **[Dev.to](https://developers.forem.com/api)** aporta artículos de programación con portada, etiquetas y tiempo de lectura.
- **[Hacker News, vía Algolia](https://hn.algolia.com/api)** aporta las noticias tecnológicas del momento.
- **[Spaceflight News](https://api.spaceflightnewsapi.net/v4/docs/)** aporta noticias de ciencia, ingeniería y espacio con imagen y resumen.

## Capturas



## Cómo usarla

El feed muestra los artículos en una lista de Jetpack Compose. Puedes filtrar por Kotlin, Android, IA, Web, Ciberseguridad, DevOps, Cloud o Ciencia & Espacio con los chips de la parte superior. Desliza hacia abajo desde el inicio para actualizar. Al llegar al final, la app solicita la siguiente página.

Toca un artículo para ver un extracto. En Dev.to sale de los primeros párrafos, en Spaceflight News es su resumen y en Hacker News se completa con comentarios que citan a su autor. Desde ahí puedes abrir el texto completo en una pestaña personalizada del navegador o guardarlo en **Favoritos**. La lista y las descripciones se conservan en el dispositivo. Para ver el extracto ampliado o leer el artículo completo necesitas conexión.

La interfaz sigue el modo claro u oscuro del sistema, con una paleta de grafito, cian e índigo. Las noticias sin portada muestran una imagen propia.

## Arquitectura

El proyecto sigue MVVM y divide el código de `es.devfeed` en tres capas.

- **domain** define el modelo `Article` y el contrato `ArticleRepository`.
- **data** implementa el repositorio con Retrofit. Cada API es un `ArticleSource` que traduce la categoría a su propia búsqueda y convierte sus DTO en artículos. `NewsRepository` las consulta en paralelo y alterna los resultados. Si una falla o tarda más de seis segundos, se muestran las demás. `TextCleaner` limpia el Markdown y el HTML de los extractos. DataStore Preferences guarda cada marcador por su identificador.
- **ui** contiene las pantallas de Compose y los ViewModels. `FeedViewModel` gestiona el filtro, la paginación y el artículo seleccionado. `BookmarkViewModel` expone los artículos guardados.

Las corrutinas ejecutan las peticiones y las operaciones de almacenamiento. Compose observa los flujos de estado según el ciclo de vida de la pantalla. Durante la primera carga, `UiState.Loading` muestra un brillo animado. `Success` presenta el contenido y conserva la lista durante las actualizaciones. Si falla la primera petición, `Error` ofrece un botón para reintentar. Si falla una página posterior, el botón aparece al final de la lista.

Coil carga las portadas de forma asíncrona. AndroidX Browser abre los enlaces mediante Custom Tabs.

## Compilación

Abre el proyecto en Android Studio con JDK 21 y Android SDK 36. La app requiere Android 8.0 o posterior. Para ejecutar los tests, generar el APK y pasar las comprobaciones de Android Lint en Windows, usa PowerShell desde la raíz del proyecto.

```powershell
.\gradlew.bat test assembleDebug lintDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`.
