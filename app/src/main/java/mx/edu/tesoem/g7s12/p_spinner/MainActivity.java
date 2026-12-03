package mx.edu.tesoem.g7s12.p_spinner;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.PopupWindow;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pantalla principal de la Pokédex.
 *
 * Flujo: al iniciar descarga de WikiDex la lista de Pokémon y llena el Spinner.
 * Al elegir un Pokémon en el Spinner (o encontrarlo con el buscador) abre una
 * ficha flotante (PopupWindow) y descarga en ella la descripción y la imagen del
 * artículo. Un toque fuera de la ficha la cierra.
 */
public class MainActivity extends AppCompatActivity
        implements AdapterView.OnItemSelectedListener {

    private static final String TAG = "Pokedex"; // etiqueta de los mensajes en Logcat

    // Vistas de activity_main.xml
    private View raiz;
    private MaterialToolbar barraSuperior;
    private TextInputLayout campoBusqueda;
    private TextInputEditText textoBusqueda;
    private Button botonBuscar;
    private Spinner spinnerPokemon;
    private Spinner spinnerGeneracion;
    private Spinner spinnerTipo;
    private Button botonVerFicha;
    private LinearProgressIndicator indicadorCarga;
    private TextView textoEstado;
    private Button botonReintentar;

    // Datos: lista que muestra el Spinner (posición 0 = marcador) y su adaptador
    private final List<Pokemon> pokedex = new ArrayList<>();
    // Copia de todos los datos recibidos desde WikiDex; el filtro no modifica esta lista.
    private final List<Pokemon> listaCompleta = new ArrayList<>();
    private PokemonSpinnerAdapter adaptador;
    // Los tipos disponibles se calculan desde los datos reales de WikiDex.
    private final List<String> opcionesTipos = new ArrayList<>();
    private ArrayAdapter<String> adaptadorTipos;
    private boolean actualizandoSpinnerTipos = false;
    private WikiDexCliente wikidex;

    // Mejora 3: el archivo JSON se lee y escribe fuera del hilo de interfaz.
    private PokedexCache cacheLocal;
    private final ExecutorService operacionesCache = Executors.newSingleThreadExecutor();
    private long fechaUltimaActualizacion = 0L;
    private boolean usandoCache = false;
    private int versionSolicitud = 0;
    private static final long VIGENCIA_CACHE_MS = 24L * 60L * 60L * 1000L;

    // Ficha flotante abierta (null si no hay) y número de la petición vigente
    private PopupWindow fichaFlotante;
    private int solicitudActual = 0;

    // ------------------------------------------------------------------ Ciclo de vida
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        wikidex = new WikiDexCliente();
        cacheLocal = new PokedexCache(getApplicationContext());
        enlazarVistas();

        // Borde a borde: la raíz deja espacio para las barras del sistema y el teclado
        int separacionLista =
                getResources().getDimensionPixelSize(R.dimen.separacion_lista_spinner);
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, insets) -> {
            int tipos = WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.ime();
            Insets barras = insets.getInsets(tipos);
            v.setPadding(barras.left, barras.top, barras.right, barras.bottom);

            // El Spinner calcula el alto de su lista ignorando la barra de
            // navegación; como la lista de 1025 Pokémon llega al fondo, Android la
            // sube esa altura y tapa el Spinner. Se compensa sumando la altura de
            // la barra al desplazamiento vertical de la lista.
            int barraNavegacion =
                    insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            spinnerPokemon.setDropDownVerticalOffset(separacionLista + barraNavegacion);
            return insets;
        });

        configurarBarraSuperior();
        configurarBuscador();
        configurarSpinner();
        configurarFiltroGeneraciones();
        configurarFiltroTipos();
        configurarCarga();
        cargarDesdeCache();
    }

    @Override
    protected void onDestroy() {
        cerrarFicha();      // evita «window leaked» si la ficha sigue abierta
        wikidex.cerrar();   // detiene hilos y descarta respuestas pendientes
        operacionesCache.shutdown(); // permite completar la última escritura JSON
        super.onDestroy();
    }

    private void enlazarVistas() {
        raiz = findViewById(R.id.main);
        barraSuperior = findViewById(R.id.barraSuperior);
        campoBusqueda = findViewById(R.id.campoBusqueda);
        textoBusqueda = findViewById(R.id.textoBusqueda);
        botonBuscar = findViewById(R.id.botonBuscar);
        spinnerPokemon = findViewById(R.id.spinnerPokemon);
        spinnerGeneracion = findViewById(R.id.spinnerGeneracion);
        spinnerTipo = findViewById(R.id.spinnerTipo);
        botonVerFicha = findViewById(R.id.botonVerFicha);
        indicadorCarga = findViewById(R.id.indicadorCarga);
        textoEstado = findViewById(R.id.textoEstado);
        botonReintentar = findViewById(R.id.botonReintentar);
    }

    // ------------------------------------------------------------------ Barra superior
    private void configurarBarraSuperior() {
        // La acción del menú (app:menu) vuelve a descargar la lista
        barraSuperior.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.accion_recargar) {
                cargarPokedex();
                return true;
            }
            return false;
        });
    }

    // ------------------------------------------------------------------ Buscador
    private void configurarBuscador() {
        botonBuscar.setOnClickListener(v -> buscarPokemon());

        // La tecla «Buscar» del teclado (imeOptions="actionSearch") equivale al botón
        textoBusqueda.setOnEditorActionListener((v, accion, evento) -> {
            if (accion == EditorInfo.IME_ACTION_SEARCH) {
                buscarPokemon();
                return true;
            }
            return false;
        });

        // Al escribir de nuevo se borran el error y el contador anteriores
        textoBusqueda.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int i, int c, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int i, int a, int c) {
                campoBusqueda.setError(null);
                campoBusqueda.setHelperText(getString(R.string.ayuda_busqueda));
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    /**
     * Busca por nombre (completo o parcial, sin distinguir mayúsculas ni acentos)
     * o por número. Selecciona la coincidencia en el Spinner y abre su ficha. Si
     * se vuelve a pulsar Buscar con el mismo texto, avanza a la siguiente
     * coincidencia (de forma cíclica).
     */
    private void buscarPokemon() {
        Editable editable = textoBusqueda.getText();
        String escrito = editable != null ? editable.toString().trim() : "";
        String consulta = normalizar(escrito);
        if (consulta.isEmpty()) {
            campoBusqueda.setError(getString(R.string.error_busqueda_vacia));
            return;
        }

        // Posiciones del Spinner que coinciden (la 0 es el marcador y se omite)
        List<Integer> coincidencias = new ArrayList<>();
        for (int i = 1; i < pokedex.size(); i++) {
            if (coincide(pokedex.get(i), consulta)) {
                coincidencias.add(i);
            }
        }
        if (coincidencias.isEmpty()) {
            campoBusqueda.setError(
                    getString(R.string.error_sin_coincidencias, escrito));
            return;
        }

        // Primera coincidencia posterior a la selección actual; si no hay, la primera
        int actual = spinnerPokemon.getSelectedItemPosition();
        int indice = 0;
        for (int k = 0; k < coincidencias.size(); k++) {
            if (coincidencias.get(k) > actual) {
                indice = k;
                break;
            }
        }

        campoBusqueda.setError(null);
        campoBusqueda.setHelperText(getString(R.string.ayuda_coincidencia,
                indice + 1, coincidencias.size()));
        ocultarTeclado();
        seleccionarYMostrar(coincidencias.get(indice));
    }

    /** Solo dígitos: compara con el número; si no, busca el texto en el nombre. */
    private static boolean coincide(Pokemon pokemon, String consulta) {
        if (consulta.matches("\\d+")) {
            String sinCeros = consulta.replaceFirst("^0+(?!$)", ""); // «025» → «25»
            return String.valueOf(pokemon.getNumero()).equals(sinCeros);
        }
        return normalizar(pokemon.getNombre()).contains(consulta);
    }

    // ------------------------------------------------------------------ Spinner
    private void configurarSpinner() {
        // La posición 0 es un marcador: la selección inicial no abre ninguna ficha
        pokedex.add(Pokemon.marcador(getString(R.string.spinner_marcador)));
        adaptador = new PokemonSpinnerAdapter(this, pokedex);
        spinnerPokemon.setAdapter(adaptador);
        spinnerPokemon.setOnItemSelectedListener(this);

        // onItemSelected no se repite si se elige la MISMA posición:
        // este botón reabre la ficha del Pokémon elegido
        botonVerFicha.setOnClickListener(v -> {
            Pokemon elegido = (Pokemon) spinnerPokemon.getSelectedItem();
            if (elegido != null && !elegido.esMarcador()) {
                mostrarFicha(elegido);
            }
        });
    }

    // ------------------------------------------------------------------ Mejora 2: filtro de generaciones
    /** Llena el Spinner con las nueve generaciones y la opción para ver todas. */
    private void configurarFiltroGeneraciones() {
        String[] opciones = {
                "Todas las generaciones",
                "1ª generación · Kanto",
                "2ª generación · Johto",
                "3ª generación · Hoenn",
                "4ª generación · Sinnoh",
                "5ª generación · Teselia",
                "6ª generación · Kalos",
                "7ª generación · Alola",
                "8ª generación · Galar",
                "9ª generación · Paldea"
        };

        ArrayAdapter<String> opcionesAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, opciones);
        opcionesAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        spinnerGeneracion.setAdapter(opcionesAdapter);
        spinnerGeneracion.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                aplicarFiltros();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // Conservamos el filtro previo si no hay una selección nueva.
            }
        });
    }

    // ------------------------------------------------------------------ Mejora 2: filtro dinámico de tipos
    /** Inicializa el Spinner; las opciones reales se llenan después de descargar WikiDex. */
    private void configurarFiltroTipos() {
        opcionesTipos.add("Todos los tipos");
        adaptadorTipos = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, opcionesTipos);
        adaptadorTipos.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerTipo.setAdapter(adaptadorTipos);
        spinnerTipo.setEnabled(false);
        spinnerTipo.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!actualizandoSpinnerTipos) {
                    aplicarFiltros();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // Se conserva el estado del filtro.
            }
        });
    }

    /** Llena el Spinner con los tipos existentes en la lista, sin valores inventados. */
    private void llenarSpinnerTipos() {
        String anterior = spinnerTipo.getSelectedItem() instanceof String
                ? (String) spinnerTipo.getSelectedItem() : "Todos los tipos";

        // TreeSet evita duplicados y muestra tipos en orden alfabético.
        TreeSet<String> tipos = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Pokemon pokemon : listaCompleta) {
            for (String tipo : pokemon.getTipos()) {
                if (tipo != null && !tipo.trim().isEmpty()) {
                    tipos.add(tipo.trim());
                }
            }
        }
        actualizandoSpinnerTipos = true;
        opcionesTipos.clear();
        opcionesTipos.add("Todos los tipos");
        opcionesTipos.addAll(tipos);
        adaptadorTipos.notifyDataSetChanged();
        int indiceAnterior = opcionesTipos.indexOf(anterior);
        spinnerTipo.setSelection(Math.max(0, indiceAnterior));
        spinnerTipo.setEnabled(!listaCompleta.isEmpty());
        actualizandoSpinnerTipos = false;
    }

    /** Combina generación y tipo sin realizar solicitudes adicionales a WikiDex. */
    private void aplicarFiltros() {
        if (adaptador == null || spinnerGeneracion == null || spinnerTipo == null) {
            return;
        }
        int generacion = spinnerGeneracion.getSelectedItemPosition();
        if (generacion < 0 || generacion > 9) {
            generacion = 0;
        }
        String tipoElegido = (String) spinnerTipo.getSelectedItem();
        boolean todosLosTipos = tipoElegido == null
                || "Todos los tipos".equals(tipoElegido);
        final int[] desde = {1, 1, 152, 252, 387, 494, 650, 722, 810, 906};
        final int[] hasta = {Integer.MAX_VALUE, 151, 251, 386, 493, 649,
                721, 809, 905, Integer.MAX_VALUE};

        cerrarFicha();
        pokedex.clear();
        pokedex.add(Pokemon.marcador(getString(R.string.spinner_marcador)));
        for (Pokemon pokemon : listaCompleta) {
            int numero = pokemon.getNumero();
            boolean coincideGeneracion = generacion == 0
                    || (numero >= desde[generacion] && numero <= hasta[generacion]);
            boolean coincideTipo = todosLosTipos;
            if (!todosLosTipos) {
                for (String tipo : pokemon.getTipos()) {
                    if (tipo != null && tipoElegido.equalsIgnoreCase(tipo.trim())) {
                        coincideTipo = true;
                        break;
                    }
                }
            }
            if (coincideGeneracion && coincideTipo) {
                pokedex.add(pokemon);
            }
        }

        adaptador.notifyDataSetChanged();
        spinnerPokemon.setSelection(0);
        botonVerFicha.setEnabled(false);
        // El texto del buscador anterior ya no corresponde al nuevo subconjunto.
        textoBusqueda.setText("");
        campoBusqueda.setError(null);
        campoBusqueda.setHelperText(getString(R.string.ayuda_busqueda));

        if (!listaCompleta.isEmpty()) {
            int mostrados = pokedex.size() - 1;
            textoEstado.setText("Mostrando " + mostrados + " de "
                    + listaCompleta.size() + " Pokémon"
                    + (mostrados == 0 ? " · Prueba otros filtros" : "")
                    + "\n" + (usandoCache ? "Copia local" : "WikiDex")
                    + " · Actualizado " + fechaFormateada());
        }
    }

    /** Se invoca al elegir un elemento distinto del anterior (dedo o setSelection). */
    @Override
    public void onItemSelected(AdapterView<?> padre, View vista,
                               int posicion, long id) {
        Pokemon pokemon = adaptador.getItem(posicion);
        boolean esPokemon = pokemon != null && !pokemon.esMarcador();
        botonVerFicha.setEnabled(esPokemon);
        if (esPokemon) {
            mostrarFicha(pokemon);
        }
    }

    /** Se invoca si la selección desaparece, por ejemplo si el adaptador se vacía. */
    @Override
    public void onNothingSelected(AdapterView<?> padre) {
        botonVerFicha.setEnabled(false);
    }

    /** Selecciona una posición; si ya estaba elegida, abre la ficha directamente. */
    private void seleccionarYMostrar(int posicion) {
        if (spinnerPokemon.getSelectedItemPosition() == posicion) {
            mostrarFicha(pokedex.get(posicion));
        } else {
            spinnerPokemon.setSelection(posicion); // → onItemSelected → mostrarFicha
        }
    }

    // ------------------------------------------------------------------ Carga
    private void configurarCarga() {
        botonReintentar.setOnClickListener(v -> cargarPokedex());
    }

    /**
     * Al abrir la app, primero se muestra el JSON guardado (si existe).
     * Se consulta WikiDex si no existe caché o si tiene más de 24 horas.
     */
    private void cargarDesdeCache() {
        final int solicitud = ++versionSolicitud;
        indicadorCarga.show();
        textoEstado.setText("Buscando lista guardada...");
        operacionesCache.execute(() -> {
            PokedexCache.Snapshot datos = null;
            try {
                datos = cacheLocal.leer();
            } catch (Exception e) {
                Log.w(TAG, "No se pudo leer la caché; se intentará WikiDex", e);
            }
            final PokedexCache.Snapshot resultado = datos;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || solicitud != versionSolicitud) return;
                if (resultado != null && !resultado.pokemon.isEmpty()) {
                    mostrarCatalogo(resultado.pokemon,
                            resultado.actualizadoEnMillis, true);
                    boolean vencida = resultado.actualizadoEnMillis <= 0
                            || System.currentTimeMillis() - resultado.actualizadoEnMillis
                            >= VIGENCIA_CACHE_MS;
                    if (vencida && hayConexion()) cargarPokedex();
                } else if (hayConexion()) {
                    cargarPokedex();
                } else {
                    mostrarError("No hay Internet ni una lista guardada. "
                            + "Conéctate una vez para descargar la Pokédex.");
                }
            });
        });
    }

    /** Descarga desde WikiDex; el icono Recargar fuerza esta actualización. */
    private void cargarPokedex() {
        cerrarFicha();
        if (!hayConexion()) {
            indicadorCarga.hide();
            if (!listaCompleta.isEmpty()) {
                Snackbar.make(raiz, "Sin conexión: se conservan los Pokémon "
                        + "guardados", Snackbar.LENGTH_LONG).show();
                textoEstado.setText("Sin Internet · Mostrando lista disponible\n"
                        + "Última actualización: " + fechaFormateada());
            } else {
                mostrarError(getString(R.string.error_sin_conexion));
            }
            return;
        }

        final int solicitud = ++versionSolicitud;
        indicadorCarga.show();
        textoEstado.setText("Actualizando la Pokédex desde WikiDex...");
        botonReintentar.setVisibility(View.GONE);
        // Si hay datos anteriores, se pueden consultar durante la actualización.
        if (listaCompleta.isEmpty()) {
            spinnerPokemon.setEnabled(false);
            botonBuscar.setEnabled(false);
        }

        wikidex.obtenerPokedex(new WikiDexCliente.Respuesta<List<Pokemon>>() {
            @Override
            public void exito(List<Pokemon> lista) {
                if (isFinishing() || isDestroyed() || solicitud != versionSolicitud) return;
                if (lista == null || lista.isEmpty()) {
                    if (listaCompleta.isEmpty()) mostrarError("WikiDex devolvió una lista vacía");
                    else indicadorCarga.hide();
                    return;
                }
                long fecha = System.currentTimeMillis();
                mostrarCatalogo(lista, fecha, false);

                // Hacemos una COPIA inmutable para no guardar un filtro accidentalmente.
                final List<Pokemon> copiaCompleta = new ArrayList<>(lista);
                operacionesCache.execute(() -> {
                    try {
                        cacheLocal.guardar(copiaCompleta);
                    } catch (Exception fallo) {
                        Log.e(TAG, "No se pudo guardar la copia local", fallo);
                        runOnUiThread(() -> {
                            if (!isFinishing() && !isDestroyed()) {
                                Snackbar.make(raiz,
                                        "Se descargaron datos, pero no se pudieron guardar",
                                        Snackbar.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }

            @Override
            public void error(Exception causa) {
                if (isFinishing() || isDestroyed() || solicitud != versionSolicitud) return;
                if (!listaCompleta.isEmpty()) {
                    indicadorCarga.hide();
                    botonReintentar.setVisibility(View.VISIBLE);
                    textoEstado.setText("No se pudo actualizar; se conserva la lista "
                            + "anterior.\nÚltima actualización: " + fechaFormateada());
                } else {
                    mostrarError(getString(R.string.error_carga, causa.getMessage()));
                }
            }
        });
    }

    /** Alimenta ambos filtros y el Spinner a partir de datos de red o JSON. */
    private void mostrarCatalogo(List<Pokemon> lista, long fecha, boolean cache) {
        listaCompleta.clear();
        listaCompleta.addAll(lista);
        fechaUltimaActualizacion = fecha;
        usandoCache = cache;
        spinnerPokemon.setEnabled(true);
        botonBuscar.setEnabled(true);
        indicadorCarga.hide();
        botonReintentar.setVisibility(View.GONE);
        barraSuperior.setSubtitle(getResources().getQuantityString(
                R.plurals.subtitulo_total, lista.size(), lista.size()));
        llenarSpinnerTipos();
        aplicarFiltros();
    }

    /** Fecha visible en la pantalla para documentar la actualización. */
    private String fechaFormateada() {
        if (fechaUltimaActualizacion <= 0) return "desconocida";
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                .format(new Date(fechaUltimaActualizacion));
    }

    private void mostrarError(String mensaje) {
        indicadorCarga.hide();
        textoEstado.setText(mensaje);
        botonReintentar.setVisibility(View.VISIBLE);
    }

    // ------------------------------------------------------------------ Ficha flotante
    /**
     * Abre la ficha del Pokémon en un PopupWindow: un contenedor flotante sobre
     * la Activity. La cabecera se llena al instante con los datos de la lista; la
     * descripción y la imagen llegan después desde WikiDex (cargarDescripcion).
     */
    private void mostrarFicha(Pokemon pokemon) {
        cerrarFicha();

        // El contenido aún no tiene padre: lo tendrá dentro de la ventana flotante
        View contenido = getLayoutInflater().inflate(R.layout.popup_pokemon, null);
        TextView textoNumero = contenido.findViewById(R.id.textoNumero);
        TextView textoNombre = contenido.findViewById(R.id.textoNombre);
        textoNumero.setText(pokemon.getNumeroFormateado());
        textoNombre.setText(pokemon.getNombre());

        // Un Chip por tipo; sin style, el tema aplica Widget.Material3.Chip.Assist
        ChipGroup grupoTipos = contenido.findViewById(R.id.grupoTipos);
        for (String tipo : pokemon.getTipos()) {
            Chip chip = new Chip(this);
            chip.setText(tipo);
            chip.setClickable(false);
            grupoTipos.addView(chip);
        }

        // Ancho: pantalla menos los márgenes, sin pasar del máximo (tabletas)
        int margen = getResources().getDimensionPixelSize(R.dimen.margen_ficha);
        int ancho = Math.min(
                getResources().getDisplayMetrics().widthPixels - 2 * margen,
                getResources().getDimensionPixelSize(R.dimen.ancho_maximo_ficha));

        // focusable = true (4.º argumento): la ventana recibe el foco; con
        // setOutsideTouchable(true) un toque fuera de ella la cierra (y Atrás)
        PopupWindow ficha = new PopupWindow(contenido, ancho,
                ViewGroup.LayoutParams.WRAP_CONTENT, true);
        ficha.setOutsideTouchable(true);
        ficha.setBackgroundDrawable(
                AppCompatResources.getDrawable(this, R.drawable.bg_ficha_flotante));
        ficha.setElevation(getResources().getDimension(R.dimen.elevacion_ficha));
        ficha.setAnimationStyle(android.R.style.Animation_Dialog);
        ficha.setOnDismissListener(() -> {
            if (fichaFlotante == ficha) {
                fichaFlotante = null;
                solicitudActual++; // las respuestas que lleguen tarde ya no se aplican
            }
        });
        fichaFlotante = ficha;
        ficha.showAtLocation(raiz, Gravity.CENTER, 0, 0);

        cargarDescripcion(pokemon, contenido);
    }

    // ------------------------------------------------------------------ Descripción
    private void cargarDescripcion(Pokemon pokemon, View contenido) {
        final int solicitud = ++solicitudActual;
        LinearProgressIndicator progreso = contenido.findViewById(R.id.progresoDetalle);
        TextView descripcion = contenido.findViewById(R.id.textoDescripcion);
        ImageView imagen = contenido.findViewById(R.id.imagenPokemon);
        Button botonWikidex = contenido.findViewById(R.id.botonAbrirWikidex);

        // La caché incluye catálogo y filtros; las fichas completas requieren Internet.
        if (!hayConexion()) {
            progreso.setVisibility(View.GONE);
            descripcion.setText("Sin conexión: el nombre, número y tipos están "
                    + "disponibles sin Internet. Para ver la descripción e imagen "
                    + "de WikiDex, vuelve a conectarte.");
            return;
        }

        wikidex.obtenerDetalle(pokemon.getNombre(),
                new WikiDexCliente.Respuesta<DetallePokemon>() {
                    @Override
                    public void exito(DetallePokemon detalle) {
                        if (solicitud != solicitudActual) {
                            return; // la ficha se cerró o ya se abrió otra
                        }
                        progreso.setVisibility(View.GONE); // GONE: no deja hueco en la ficha
                        descripcion.setText(detalle.getDescripcion().isEmpty()
                                ? getString(R.string.ficha_sin_descripcion)
                                : detalle.getDescripcion());
                        configurarAcciones(botonWikidex, detalle.getUrlPagina());
                        if (detalle.getUrlImagen() != null) {
                            cargarImagen(pokemon, detalle.getUrlImagen(), imagen, solicitud);
                        }
                    }

                    @Override
                    public void error(Exception causa) {
                        if (solicitud == solicitudActual) {
                            progreso.setVisibility(View.GONE);
                            descripcion.setText(
                                    getString(R.string.ficha_error, causa.getMessage()));
                        }
                    }
                });
    }

    /** Segunda petición: la miniatura del artículo. */
    private void cargarImagen(Pokemon pokemon, String url, ImageView imagen,
                              int solicitud) {
        wikidex.descargarImagen(url, new WikiDexCliente.Respuesta<Bitmap>() {
            @Override
            public void exito(Bitmap bitmap) {
                if (solicitud == solicitudActual) {
                    imagen.setPadding(0, 0, 0, 0);
                    imagen.setImageBitmap(bitmap);
                }
            }

            @Override
            public void error(Exception causa) {
                // Se conserva el icono genérico y el fallo queda en Logcat
                Log.w(TAG, "Sin imagen para " + pokemon.getNombre(), causa);
            }
        });
    }

    // ------------------------------------------------------------------ Acciones
    /** Habilita «Ver en WikiDex»: abre el artículo con un Intent implícito. */
    private void configurarAcciones(Button botonWikidex, String urlPagina) {
        botonWikidex.setEnabled(true);
        botonWikidex.setOnClickListener(v -> {
            cerrarFicha();
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(urlPagina)));
            } catch (ActivityNotFoundException sinNavegador) {
                Snackbar.make(raiz, R.string.error_sin_navegador,
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void cerrarFicha() {
        if (fichaFlotante != null) {
            fichaFlotante.dismiss(); // dispara el OnDismissListener
        }
    }

    // ------------------------------------------------------------------ Utilidades
    /**
     * Minúsculas, sin acentos y solo letras o dígitos:
     * «Flabébé» → «flabebe», «Mr. Mime» → «mrmime».
     */
    private static String normalizar(String texto) {
        String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinAcentos.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    /** true si la red activa ofrece Internet (requiere ACCESS_NETWORK_STATE). */
    private boolean hayConexion() {
        ConnectivityManager red = getSystemService(ConnectivityManager.class);
        NetworkCapabilities capacidades =
                red.getNetworkCapabilities(red.getActiveNetwork());
        return capacidades != null && capacidades.hasCapability(
                NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void ocultarTeclado() {
        WindowCompat.getInsetsController(getWindow(), textoBusqueda)
                .hide(WindowInsetsCompat.Type.ime());
        textoBusqueda.clearFocus();
    }
}

