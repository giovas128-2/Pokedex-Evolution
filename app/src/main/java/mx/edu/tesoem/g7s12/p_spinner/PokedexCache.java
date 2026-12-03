package mx.edu.tesoem.g7s12.p_spinner;

import android.content.Context;
import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Mejora 3: conserva la lista nacional en JSON en el almacenamiento interno.
 * Esta clase realiza E/S de disco y debe invocarse en un hilo de fondo.
 * El fichero se guarda en filesDir para que persista entre aperturas y cierres.
 * AtomicFile evita que una actualización interrumpida dañe la copia anterior.
 * Solo almacena número, nombre y tipos; no almacena imágenes ni descripciones.
 */
public final class PokedexCache {
    private static final String NOMBRE_ARCHIVO = "pokedex_wikidex_cache_v1.json";
    private final AtomicFile archivo;

    public static final class Snapshot {
        public final List<Pokemon> pokemon;
        public final long actualizadoEnMillis;

        Snapshot(List<Pokemon> pokemon, long actualizadoEnMillis) {
            this.pokemon = pokemon;
            this.actualizadoEnMillis = actualizadoEnMillis;
        }
    }

    public PokedexCache(Context contexto) {
        archivo = new AtomicFile(new File(contexto.getApplicationContext().getFilesDir(),
                NOMBRE_ARCHIVO));
    }

    public Snapshot leer() throws IOException, JSONException {
        if (!archivo.getBaseFile().exists()) return null;

        String texto = new String(archivo.readFully(), StandardCharsets.UTF_8);
        JSONObject raiz = new JSONObject(texto);
        JSONArray entradas = raiz.getJSONArray("pokemon");
        List<Pokemon> lista = new ArrayList<>();
        for (int i = 0; i < entradas.length(); i++) {
            JSONObject registro = entradas.getJSONObject(i);
            int numero = registro.getInt("numero");
            String nombre = registro.getString("nombre");
            if (numero <= 0 || nombre.trim().isEmpty()) continue;
            JSONArray tiposJson = registro.getJSONArray("tipos");
            List<String> tipos = new ArrayList<>();
            for (int j = 0; j < tiposJson.length(); j++) {
                tipos.add(tiposJson.getString(j));
            }
            lista.add(new Pokemon(numero, nombre, tipos));
        }
        if (lista.isEmpty()) throw new IOException("La copia local está vacía");
        return new Snapshot(lista, raiz.optLong("actualizadoEnMillis", 0L));
    }

    public long guardar(List<Pokemon> pokedex) throws IOException, JSONException {
        if (pokedex == null || pokedex.isEmpty()) {
            throw new IOException("No se puede guardar una lista vacía");
        }
        long fecha = System.currentTimeMillis();
        JSONObject raiz = new JSONObject();
        raiz.put("actualizadoEnMillis", fecha);
        JSONArray entradas = new JSONArray();
        for (Pokemon pokemon : pokedex) {
            if (pokemon == null || pokemon.esMarcador()) continue;
            JSONObject registro = new JSONObject();
            registro.put("numero", pokemon.getNumero());
            registro.put("nombre", pokemon.getNombre());
            JSONArray tipos = new JSONArray();
            for (String tipo : pokemon.getTipos()) tipos.put(tipo);
            registro.put("tipos", tipos);
            entradas.put(registro);
        }
        if (entradas.length() == 0) throw new IOException("No hay Pokémon válidos");
        raiz.put("pokemon", entradas);

        FileOutputStream salida = null;
        try {
            salida = archivo.startWrite();
            salida.write(raiz.toString().getBytes(StandardCharsets.UTF_8));
            archivo.finishWrite(salida);
            return fecha;
        } catch (IOException | RuntimeException ex) {
            if (salida != null) archivo.failWrite(salida);
            throw ex;
        }
    }
}
