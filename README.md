# DevFeed

DevFeed es una aplicación Android escrita en Kotlin para descubrir artículos de tecnología y programación. Elegí la API pública de DEV porque permite consultar artículos sin una clave y devuelve la portada cuando el autor ha incluido una. También ofrece etiquetas y una estimación del tiempo de lectura.

## Capturas

<img width="1282" height="791" alt="image" src="https://github.com/user-attachments/assets/ba9cc91f-d60d-485c-a03d-7959994f3302" />
<img width="1280" height="488" alt="image" src="https://github.com/user-attachments/assets/f5f0b1af-fa69-426d-beb7-587d8aa1b493" />
<img width="1259" height="787" alt="image" src="https://github.com/user-attachments/assets/1ba58cab-7f1e-4102-934c-fe418030dc7c" />


## Cómo usarla

El feed muestra los artículos en una lista de Jetpack Compose. Puedes filtrar por Kotlin, JavaScript, Android o IA con los chips de la parte superior. Desliza hacia abajo desde el inicio para actualizar. Al llegar al final, la app solicita la siguiente página.

Toca un artículo para ver su resumen. Desde ahí puedes abrir el texto completo en una pestaña personalizada del navegador o guardarlo en **Leer después**. La lista y los resúmenes se conservan en el dispositivo. Para leer el artículo completo necesitas conexión.

## Arquitectura

El proyecto sigue MVVM y divide el código de `es.devfeed` en tres capas.

- **domain** define el modelo `Article` y el contrato `ArticleRepository`.
- **data** implementa el repositorio con Retrofit. Cada petición a `GET https://dev.to/api/articles` pide 20 artículos y aplica la etiqueta seleccionada. Gson convierte el JSON en DTO y el repositorio los transforma en artículos. DataStore Preferences guarda cada marcador por su identificador.
- **ui** contiene las pantallas de Compose y los ViewModels. `FeedViewModel` gestiona el filtro, la paginación y el artículo seleccionado. `BookmarkViewModel` expone los artículos guardados.

Las corrutinas ejecutan las peticiones y las operaciones de almacenamiento. Compose observa los flujos de estado según el ciclo de vida de la pantalla. Durante la primera carga, `UiState.Loading` muestra un brillo animado. `Success` presenta el contenido y conserva la lista durante las actualizaciones. Si falla la primera petición, `Error` ofrece un botón para reintentar. Si falla una página posterior, el botón aparece al final de la lista.

Coil carga las portadas de forma asíncrona. AndroidX Browser abre los enlaces mediante Custom Tabs.

## Compilación

Abre el proyecto en Android Studio con JDK 21 y Android SDK 36. La app requiere Android 8.0 o posterior. Para generar el APK y ejecutar las comprobaciones de Android Lint en Windows, usa PowerShell desde la raíz del proyecto.

```powershell
.\gradlew.bat assembleDebug lintDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`.
