# Pokédex Evolution
### Proyecto individual · Diseño y Desarrollo de Interfaces Móviles

**Alumno:** Hernández Pizano César Giovanni  
**Institución:** Tecnológico de Estudios Superiores del Oriente del Estado de México (TESOEM)  
**Carrera:** Ingeniería en Sistemas Computacionales  
**Asignatura:** Diseño y Desarrollo de Interfaces Móviles  
**Grupo:** Por completar  
**Fecha límite de entrega:** 17 de diciembre de 2026  
**Desarrollo:** Android Studio · Java · XML · Material Design 3 y Material You

> **Pokédex Evolution** es una mejora individual de la [Práctica 7: P_Spinner_pokedex](https://github.com/mokosoft/P_Spinner_pokedex), elaborada por el profesor **Gustavo Moisés Romero González**. La aplicación original y sus componentes sirven como punto de partida; las mejoras individuales y sus evidencias se describen aquí y en la documentación del proyecto.

## Vista previa de la aplicación

| Búsqueda | Ficha de Pokémon | Filtros de generaciones |
|:---:|:---:|:---:|
| ![Buscador rediseñado](docs/evidencias/01_inicio_y_busqueda.png) | ![Ficha Bulbasaur](docs/evidencias/02_ficha_bulbasaur.png) | ![Generaciones](docs/evidencias/03_spinner_generaciones.png) |

## Objetivo

Diseñar y desarrollar una interfaz Android más accesible para consultar Pokémon por **nombre o número nacional**, filtrar la lista por **generación y tipo** y **guardar los datos básicos de WikiDex en caché** para poder seguir consultándolos cuando no hay Internet.

## Tres propuestas de mejora implementadas

| Mejora | Cambios implementados | Archivo principal |
|---|---|---|
| **1. Rediseño de la interfaz** | Nueva organización con cabecera, buscador, tarjetas Material 3, controles de exploración y estado de datos. Se conserva el soporte de color dinámico de Material You en dispositivos compatibles. | `app/src/main/res/layout/activity_main.xml` |
| **2. Filtrado y llenado del Spinner** | Se agregaron filtros por generaciones **1.ª a 9.ª** y tipos Pokémon. Ambos se pueden combinar y actualizan el Spinner principal sin hacer una petición de red por cada cambio. | `MainActivity.java` |
| **3. Caché y actualización** | La Pokédex se almacena como **JSON** en el almacenamiento privado mediante `AtomicFile`. La app muestra la fecha, permite actualización manual e intenta refrescar después de 24 h cuando hay conexión. | `PokedexCache.java` y `MainActivity.java` |

### Resultados de pruebas en el emulador

Durante las pruebas realizadas en un **Pixel 4**, WikiDex entregó **1,025 registros**. Las evidencias incluyen:

- **Kanto + Dragón:** 3 Pokémon encontrados, con Dratini (#0147) y ficha detallada.
- **Kanto + Agua:** 32 de los 1,025 Pokémon disponibles.
- **Fuego:** consulta de Charmander con tipo, imagen y descripción.
- **Sin Internet:** consulta de **Poliwhirl (#0061)**, con número, nombre y tipo guardados.
- **Con Internet:** recuperación de imágenes y descripciones, y fecha de última actualización mostrada en pantalla.

**Limitación conocida:** la caché guarda **número, nombre y tipos**. Las imágenes y descripciones completas de las fichas siguen requiriendo Internet.

## Investigación, arquitectura y fases de diseño

El proyecto incluye las etapas solicitadas en la práctica:

| Etapa | Archivo |
|---|---|
| **Investigación, objetivos y fuentes** | [Documentación académica](docs/ENTREGA_INDIVIDUAL.md#1-investigación-y-planteamiento) |
| **Arquitectura y flujo de datos** | [Arquitectura de la solución](docs/ENTREGA_INDIVIDUAL.md#2-arquitectura-de-la-solución) |
| **Boceto (sketch)** | [01_boceto.svg](docs/diseno/01_boceto.svg) |
| **Esquema estructural (wireframe)** | [02_wireframe.svg](docs/diseno/02_wireframe.svg) |
| **Maquetado visual (mockup)** | [03_mockup.svg](docs/diseno/03_mockup.svg) |
| **Capturas reales del emulador** | [Índice de evidencias](docs/evidencias/README.md) |
| **Reporte de evidencias en PDF** | [Evidencias_Reales_Pokedex_Evolution.pdf](docs/Evidencias_Reales_Pokedex_Evolution.pdf) |

> Los bocetos, wireframes y mockups son **propuestas de diseño**; las imágenes de `docs/evidencias/` son **capturas de la implementación real**.

## Arquitectura general

```mermaid
flowchart TD
    A["PokedexApp · Material You"] --> B["MainActivity · interfaz"]
    B --> C["Filtros: generación y tipo"]
    C --> D["PokemonSpinnerAdapter · listado"]
    B --> E["PokedexCache · JSON local"]
    B --> F["WikiDexCliente · peticiones HTTP"]
    F --> G["API de WikiDex"]
    D --> H["Ficha Pokémon"]
    H --> F
```

**Componentes principales:**
- `MainActivity.java`: eventos de búsqueda, filtros, carga, estados y ficha.
- `Pokemon.java` / `DetallePokemon.java`: modelos de datos.
- `PokemonSpinnerAdapter.java`: presentación de elementos en el Spinner.
- `WikiDexCliente.java`: acceso a la API de MediaWiki de WikiDex en segundo plano.
- `PokedexCache.java`: lectura y escritura JSON en almacenamiento interno.
- `PokedexApp.java`: aplicación y configuración de Material You.

## Cómo ejecutar el proyecto

1. Clonar el repositorio:

   ```bash
   git clone https://github.com/giovas128-2/Pokedex-Evolution.git
   ```

2. Abrir la carpeta clonada mediante **Android Studio → File → Open**.
3. Sincronizar el proyecto con Gradle (el repositorio utiliza **AGP 9.3.0**).
4. Seleccionar un emulador o dispositivo Android compatible; en las pruebas se utilizó un **Pixel 4**.
5. Ejecutar con **Run ▶** y permitir la conexión a Internet para descargar el listado de WikiDex.
6. Probar los filtros y, para validar la caché, desconectar Internet **solo en el emulador** y reiniciar la aplicación sin borrar sus datos.

## Material 3 y Material You

El proyecto utiliza `Theme.Material3.DayNight.NoActionBar`, componentes Material y `DynamicColors.applyToActivitiesIfAvailable(this)` para aplicar una paleta dinámica cuando Android y el dispositivo lo admiten.

**Pendiente de evidencia adicional:** adjuntar dos capturas comparativas con diferentes paletas de color del sistema, si se solicita demostrar visualmente el cambio dinámico.

## Evidencias y documentación

![Filtros combinados Kanto y Dragón](docs/evidencias/07_kanto_dragon_3_resultados.png)

![Consulta sin conexión de Poliwhirl](docs/evidencias/08_consulta_sin_internet.png)

**[Consultar las 11 capturas con su explicación](docs/evidencias/README.md)** · **[Leer documentación académica completa](docs/ENTREGA_INDIVIDUAL.md)**

## Fuentes y atribución

Este proyecto toma como base la práctica original [P_Spinner_pokedex — mokosoft](https://github.com/mokosoft/P_Spinner_pokedex) de **M. en S.C.D. Gustavo Moisés Romero González**. Se mantiene el reconocimiento del material didáctico y de la fuente de información Pokémon.

- [WikiDex](https://www.wikidex.net/) — textos e imágenes; atribución conforme a su licencia indicada en la aplicación.
- [API de MediaWiki](https://www.mediawiki.org/wiki/API:Main_page) — consulta de contenidos.
- [Material Design 3](https://m3.material.io/) — componentes y principios de diseño.
- [Color dinámico en Android](https://developer.android.com/develop/ui/views/theming/dynamic-colors) — implementación de Material You.
- [AtomicFile en Android](https://developer.android.com/reference/android/util/AtomicFile) — persistencia segura de datos.

---

**Proyecto individual de Hernández Pizano César Giovanni · TESOEM · 2026**
