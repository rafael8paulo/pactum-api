package br.com.rpx.pactumapi.config.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Janela deslizante em memória (uma instância da API). O número de chaves é limitado e a
 * menos usada é descartada, para que o próprio limitador não esgote a memória.
 */
public class LimitadorDeTentativas {

    private static final int MAX_CHAVES = 10_000;

    private final Clock clock;
    private final Map<String, Deque<Instant>> tentativas = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Deque<Instant>> maisAntiga) {
            return size() > MAX_CHAVES;
        }
    };

    public LimitadorDeTentativas(Clock clock) {
        this.clock = clock;
    }

    /**
     * Registra uma tentativa, se ainda couber na janela.
     *
     * @return {@link Duration#ZERO} se registrou; senão, quanto falta para liberar.
     */
    public synchronized Duration registrar(String chave, int maximo, Duration janela) {
        Instant agora = clock.instant();
        Deque<Instant> registros = tentativas.computeIfAbsent(chave, k -> new ArrayDeque<>());
        while (!registros.isEmpty() && !registros.peekFirst().plus(janela).isAfter(agora)) {
            registros.pollFirst();
        }
        if (registros.size() >= maximo) {
            return Duration.between(agora, registros.peekFirst().plus(janela));
        }
        registros.addLast(agora);
        return Duration.ZERO;
    }

    /** Desfaz o último registro (tentativa que deu certo não conta como falha). */
    public synchronized void desfazer(String chave) {
        Deque<Instant> registros = tentativas.get(chave);
        if (registros != null) {
            registros.pollLast();
        }
    }
}
