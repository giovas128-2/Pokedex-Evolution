# Pokédex Evolution — Investigación, arquitectura y diseño de interfaz

**Institución:** Tecnológico de Estudios Superiores del Oriente del Estado de México (TESOEM)  
**Carrera:** Ingeniería en Sistemas Computacionales  
**Asignatura:** Diseño y Desarrollo de Interfaces Móviles  
**Trabajo:** Proyecto individual de mejora de la práctica 7 — Spinner Pokédex  
**Estudiante:** **Hernández Pizano César Giovanni**  
**Grupo:** **Por completar**  
**Fecha de entrega:** 17 de diciembre de 2026  
**Repositorio:** https://github.com/giovas128-2/Pokedex-Evolution  
**Proyecto de referencia:** https://github.com/mokosoft/P_Spinner_pokedex — material del profesor Gustavo Moisés Romero González.

> **Distinción de autoría:** el código y el manual iniciales proceden del repositorio didáctico del profesor. Este documento describe las modificaciones realizadas sobre esa base: rediseño visual, filtrado por generación y tipo y persistencia local de datos.

## 1. Investigación y planteamiento

### 1.1 Problema original
La aplicación didáctica ya mostraba la Pokédex Nacional en un Spinner con datos obtenidos de WikiDex y permitía buscar por nombre o número. Sin embargo, al contener más de mil especies, seleccionar un Pokémon podía requerir mucho desplazamiento. Además, la versión de referencia dependía de una conexión para obtener la lista en cada inicio.

### 1.2 Objetivo general
Mejorar la experiencia de consulta de una Pokédex Android desarrollada en Java y XML mediante Material Design 3, filtros combinables y almacenamiento local de la lista descargada.

### 1.3 Objetivos específicos
- Proponer boceto, wireframe y mockup antes de implementar la interfaz.
- Adaptar el aspecto de la aplicación mediante tarjetas, jerarquía visual y componentes de Material Design 3.
- Agregar filtro por generación y por tipo con actualización del Spinner de Pokémon sin descargar la lista en cada cambio.
- Conservar la lista nacional en un archivo JSON, mostrar fecha de actualización y permitir consultas básicas sin Internet.
- Verificar las mejoras en el emulador Android, dejando evidencia de la ejecución real.

### 1.4 Tecnologías investigadas
| Herramienta | Función en el proyecto |
|---|---|
| Android Studio / Java | Desarrollo y ejecución de la aplicación |
| XML de Android | Maquetación declarativa de la pantalla |
| Material Components / Material Design 3 | Componentes, tipografía, roles de color y superficies |
| Material You | Color dinámico mediante `DynamicColors.applyToActivitiesIfAvailable`, cuando el dispositivo lo admite |
| Spinner y `ArrayAdapter` | Listas desplegables de generación, tipo y Pokémon |
| API MediaWiki de WikiDex | Lista nacional y detalles, descripción e imagen |
| `ExecutorService` y `Handler` | Trabajo de red y comunicación con el hilo principal |
| JSON + `AtomicFile` | Persistencia segura de la lista descargada en el almacenamiento interno |

Material You cambia la paleta visual de acuerdo con la configuración del sistema en dispositivos compatibles; no debe confundirse con usar únicamente un color fijo en un layout.

## 2. Arquitectura de la solución

La interfaz trabaja principalmente en `MainActivity.java`. `WikiDexCliente.java` realiza solicitudes de red, `PokemonSpinnerAdapter.java` presenta los registros y `PokedexCache.java` administra el JSON persistente. `PokedexApp.java` activa los colores dinámicos cuando están disponibles.

```mermaid
flowchart TD
    A["PokedexApp · Material You"] --> B["MainActivity · UI y controles"]
    B --> C["PokedexCache · JSON / filesDir / AtomicFile"]
    B --> D["WikiDexCliente · API de WikiDex"]
    D --> E["WikiDex · datos e imágenes"]
    B --> F["Filtros: generación + tipo"]
    F --> G["PokemonSpinnerAdapter · Spinner de Pokémon"]
    G --> H["PopupWindow · ficha Pokémon"]
    H --> D
```

**Flujo principal:** al abrirse la aplicación, se intenta leer primero el JSON local. Si no existe, o si han pasado 24 horas y hay conexión, se consulta WikiDex. Al recibir una lista nueva se actualiza el Spinner y se guarda el archivo. Los filtros por generación y tipo actúan sobre los datos cargados en memoria, sin generar nuevas peticiones por cada selección.

**Almacenamiento:** `PokedexCache.java` guarda número, nombre, tipos y marca de tiempo. **No guarda** imágenes ni descripciones; estas se consultan en línea al abrir una ficha. El botón circular de la barra superior permite forzar una actualización.

### 2.1 Estructura de archivos principales
```text
app/src/main/
├── java/mx/edu/tesoem/g7s12/p_spinner/
│   ├── MainActivity.java
│   ├── PokedexCache.java
│   ├── WikiDexCliente.java
│   ├── Pokemon.java
│   ├── PokemonSpinnerAdapter.java
│   ├── DetallePokemon.java
│   └── PokedexApp.java
└── res/layout/
    ├── activity_main.xml
    ├── item_spinner_lista.xml
    ├── item_spinner_seleccion.xml
    └── popup_pokemon.xml
```

## 3. Fases de diseño de interfaz

### 3.1 Boceto (sketch)
![Boceto de organización inicial](diseno/01_boceto.svg)

El boceto define una pantalla vertical con cabecera, área de búsqueda, sección de filtros, selector y área de estado. Su objetivo es evaluar la **organización** antes de incorporar estilos o colores.

### 3.2 Wireframe (esquema estructural)
![Wireframe con componentes y zonas](diseno/02_wireframe.svg)

El wireframe precisa la posición y el orden de los componentes. Conserva un área de desplazamiento para pantallas pequeñas y mantiene accesibles las acciones de búsqueda y selección.

### 3.3 Mockup (maquetado visual)
![Mockup propuesto con Material 3](diseno/03_mockup.svg)

El mockup es la **propuesta de diseño**, no una captura de ejecución. Utiliza tarjetas redondeadas, un acento tonal, tipografía jerarquizada y controles desplegables. La versión final se verifica con capturas reales del emulador.

## 4. Tres propuestas de mejora implementadas

### Mejora 1. Interfaz Material Design 3 y Material You
**Antes:** organización didáctica simple, basada en buscador y Spinner.  
**Después:** se reorganiza `activity_main.xml` con cabecera informativa, secciones de búsqueda y exploración, tarjetas con bordes redondeados e indicador de estado. Los componentes se apoyan en el tema `Theme.Material3.DayNight.NoActionBar` y el color dinámico de `PokedexApp`.

**Evidencia requerida:** captura de pantalla principal y, para demostrar Material You, dos capturas de la misma app con diferentes colores del fondo o paletas compatibles del emulador.

### Mejora 2. Filtro combinable de generaciones y tipos
**Antes:** un solo Spinner para elegir entre todos los Pokémon; el buscador acepta nombre o número.  
**Después:** `spinnerGeneracion` ofrece todas las generaciones o una entre la primera y novena; `spinnerTipo` se llena con los tipos de los datos disponibles. Ambos filtros se combinan y actualizan `spinnerPokemon`, manteniendo la búsqueda y la ficha.

**Evidencia observada:** con **Kanto + Agua**, el estado mostró **32 de 1025 Pokémon**. Se mostró una ficha de **Charmander** con tipo Fuego, imagen y descripción al utilizar el filtro correspondiente.

### Mejora 3. Caché local y actualización
**Antes:** la lista se obtenía del servidor para poblar el Spinner.  
**Después:** `PokedexCache` conserva la lista en JSON dentro del almacenamiento privado de la app. La pantalla informa la última actualización. Se utiliza la caché al iniciar; cuando tiene más de 24 horas se intenta actualizar con conexión y también existe una acción manual de recarga.

**Evidencia observada:** sin conexión se mostró **Poliwhirl (#0061)** y el tipo Agua, acompañado del mensaje que indica que imágenes y descripciones requieren Internet. Al recuperar la conexión se mostró **Tentacruel (#0073)** con su imagen y descripción. Tras recargar se observó la marca de tiempo de actualización en la app.

## 5. Plan de pruebas y resultados

| Caso | Pasos | Resultado comprobado o pendiente |
|---|---|---|
| Ejecución | Abrir el proyecto en Pixel 4 y ejecutar | **Comprobado**: la app se ejecutó |
| Búsqueda | Escribir un nombre o número | **Comprobado**: se mantiene el buscador |
| Generación + tipo | Seleccionar Kanto y Agua | **Comprobado**: 32 de 1025 |
| Ficha en línea | Elegir Charmander o Tentacruel | **Comprobado**: imagen, descripción y tipo |
| Lista offline | Desactivar Wi-Fi y abrir/consultar la app | **Comprobado en captura**: Poliwhirl con datos básicos |
| Recarga | Activar conexión y usar el ícono de actualización | **Comprobado en captura**: muestra fecha de actualización |
| Material You | Comparar dos paletas de color del sistema | **Pendiente de capturas comparativas** |
| Pruebas automáticas | Ejecutar pruebas Gradle específicas | **No documentadas** |

> Los resultados son los observados durante las pruebas manuales en Android Studio y capturas compartidas. No se afirma que exista una suite automatizada aprobada.

## 6. Evidencias del emulador

Guarda en `docs/evidencias/` **capturas reales**, no mockups, con nombres como:

1. `01_pantalla_principal.png`
2. `02_filtro_generacion_tipo.png`
3. `03_ficha_en_linea.png`
4. `04_consulta_sin_internet.png`
5. `05_ultima_actualizacion.png`
6. `06_material_you_paleta_a.png` y `07_material_you_paleta_b.png`

Para capturar, utiliza el botón de cámara del emulador en Android Studio. Si una captura tiene un menú superpuesto o teclado abierto, cierra el elemento y vuelve a tomarla para que se vea la mejora con claridad. **Las capturas pendientes de subir no deben presentarse como si ya estuvieran anexas.**

## 7. Instalación y reproducción

1. Clonar el repositorio: `git clone https://github.com/giovas128-2/Pokedex-Evolution.git`.
2. Abrir la carpeta clonada en Android Studio.
3. Sincronizar Gradle. El repositorio utiliza **AGP 9.3.0** tras ajustar la compatibilidad con la instalación de Android Studio usada en las pruebas.
4. Seleccionar un emulador compatible (se utilizó Pixel 4) y pulsar **Run**.
5. Con conexión, dejar que se cargue la lista de WikiDex; luego comprobar los filtros.
6. Para comprobar caché, desactivar la conexión **en el emulador**, cerrar y volver a abrir la app sin eliminar datos.

## 8. Conclusión

La práctica permitió evolucionar una app de selección simple hacia un prototipo de consulta más utilizable. Los filtros reducen el esfuerzo de selección, el diseño mejora la jerarquía visual y el almacenamiento local hace posible continuar explorando número, nombre y tipo sin conexión. Se conservan las funciones originales de ficha flotante y consulta WikiDex.

## 9. Fuentes de consulta

- Repositorio base del profesor: https://github.com/mokosoft/P_Spinner_pokedex
- Manual de práctica 7, **Retos de mejora**, pág. 77 del PDF compartido en clase.
- Material Design 3: https://m3.material.io/
- Material You / color dinámico: https://developer.android.com/develop/ui/views/theming/dynamic-colors
- API de MediaWiki: https://www.mediawiki.org/wiki/API:Main_page
- Android `AtomicFile`: https://developer.android.com/reference/android/util/AtomicFile
- API de WikiDex (fuente de datos): https://www.wikidex.net/api.php
