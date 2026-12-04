<div align="center">
  <img src="assets/metrospot-logo.png" alt="MetroSpot" width="128" height="128" />
  <h1>MetroSpot</h1>
  <p><strong>Cliente de streaming musical, radio en vivo y música local para Android con diseño Material 3 Expressive.</strong></p>

  <p>
    <a href="https://github.com/darwinsin822/MetroSpot/releases/latest">
      <img src="https://img.shields.io/github/v/release/darwinsin822/MetroSpot?style=for-the-badge&color=1ED760&labelColor=0d1117" alt="Último Release" />
    </a>
    <a href="https://github.com/darwinsin822/MetroSpot/blob/main/LICENSE">
      <img src="https://img.shields.io/github/license/darwinsin822/MetroSpot?style=for-the-badge&labelColor=0d1117" alt="Licencia GPL-3.0" />
    </a>
    <img src="https://img.shields.io/badge/Android-7.0%2B-1ED760?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117" alt="Android 7.0+" />
  </p>
</div>

---

## Capturas

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="assets/screenshots/metrospot-home.jpg" alt="MetroSpot Inicio y Radio en vivo" width="270" />
        <br />
        <sub><strong>Inicio</strong> · Mixes personalizados, chip directo de Radio y reproductor en vivo</sub>
      </td>
      <td align="center">
        <img src="assets/screenshots/metrospot-library.jpg" alt="MetroSpot Biblioteca" width="270" />
        <br />
        <sub><strong>Biblioteca</strong> · Favoritos, descargas offline, listas y música local</sub>
      </td>
    </tr>
  </table>
</div>

---

## Características principales

- **Radio en vivo integrada en Inicio:** chip directo de **Radio** con directorio global (Radio-Browser), filtros por país, género e idioma, *Tus emisoras*, *Seguir escuchando* y soporte para añadir emisoras manuales (MP3, AAC, `.m3u`, `.pls`, `.xspf` y HLS `.m3u8`).
- **Descargas rápidas y eficientes:** motor concurrente de hasta 3 descargas simultáneas, pre-resolución anticipada de streams y escritura posicional optimizada con `FileChannel`.
- **Música Local:** pestaña dedicada para explorar y reproducir archivos del dispositivo por canciones, álbumes, artistas y carpetas.
- **Importación desde Spotify y Soundiiz:** descarga directa de playlists e integración de transferencia musical mediante Soundiiz.
- **Experiencia completa sin anuncios:** diseño Material 3 Expressive en verde MetroSpot, ícono minimalista compatible con temas monocromáticos de Android 13+, letras sincronizadas con traducción/romanización, reconocimiento de canciones, Listen Together y Google Cast / DLNA.
- **Actualizaciones automáticas:** comprueba e instala nuevas versiones directamente desde tu repositorio oficial `darwinsin822/MetroSpot`, manteniendo bloqueadas las actualizaciones externas de Metrolist.

---

## Descarga

Descarga el APK firmado oficial desde la sección de releases:

- **[Descargar MetroSpot v14.0.3 APK](https://github.com/darwinsin822/MetroSpot/releases/latest)** (`Android 7.0+`)
- **Paquete:** `com.metrospot.music` · **SHA-256 (`v14.0.3`):** `369376510a4c954ba8b4b63016f60f893667ca638b85494e1bab940debbd52ee`

---

## Compilación desde el código fuente

Requiere JDK 17+ y Android SDK configurado:

```bash
./gradlew :androidApp:assembleRelease --no-daemon --max-workers=1
```

---

## Licencia

Distribuido bajo la licencia [GNU General Public License v3.0 (GPL-3.0)](LICENSE).  
Basado en la arquitectura open-source de [Metrolist](https://github.com/MetrolistGroup/Metrolist).
