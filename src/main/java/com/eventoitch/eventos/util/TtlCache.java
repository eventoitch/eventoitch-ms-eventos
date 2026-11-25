package com.eventoitch.eventos.util;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Cache en memoria con vencimiento. Evita repetir la misma consulta remota (cada una cruza internet hasta TiDB)
 * dentro de unos segundos. Solo se guardan respuestas exitosas: si el loader lanza una excepcion, no se cachea nada.
 */
public class TtlCache<K, V> {

    private record Entrada<V>(V valor, long venceEn) {
    }

    private final ConcurrentHashMap<K, Entrada<V>> mapa = new ConcurrentHashMap<>();
    private final long ttlMs;

    public TtlCache(long ttlMs) {
        this.ttlMs = ttlMs;
    }

    public V get(K clave, Supplier<V> loader) {
        long ahora = System.currentTimeMillis();
        Entrada<V> e = mapa.get(clave);
        if (e != null && e.venceEn() > ahora) {
            return e.valor();
        }
        V valor = loader.get();
        if (valor != null) {
            mapa.put(clave, new Entrada<>(valor, ahora + ttlMs));
        }
        return valor;
    }
}
