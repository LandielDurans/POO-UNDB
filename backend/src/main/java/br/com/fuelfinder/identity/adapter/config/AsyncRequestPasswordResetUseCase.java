package br.com.fuelfinder.identity.adapter.config;

import br.com.fuelfinder.identity.application.port.in.RequestPasswordResetUseCase;
import br.com.fuelfinder.identity.domain.valueobject.Email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Roda o pedido de redefinicao fora da requisicao HTTP:
 * a resposta sai na hora, com o mesmo tempo para e-mail
 * com ou sem conta, e uma falha de SMTP nao vira erro
 * para o cliente.
 *
 * A fila e limitada; cheia, o pedido e descartado (o
 * usuario pode pedir de novo). Um pedido na fila se
 * perde se a aplicacao parar; tambem basta pedir outro.
 */
final class AsyncRequestPasswordResetUseCase implements RequestPasswordResetUseCase, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AsyncRequestPasswordResetUseCase.class);

    private final RequestPasswordResetUseCase delegate;
    private final ThreadPoolExecutor executor;

    AsyncRequestPasswordResetUseCase(RequestPasswordResetUseCase delegate, int threads, int queueCapacity) {
        this.delegate = Objects.requireNonNull(delegate);

        AtomicInteger counter = new AtomicInteger();

        this.executor = new ThreadPoolExecutor(
                threads,
                threads,
                60,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queueCapacity),
                runnable -> {
                    Thread thread = new Thread(runnable, "password-reset-" + counter.incrementAndGet());
                    thread.setDaemon(true);
                    return thread;
                },
                (runnable, pool) -> log.warn("Fila de redefinicao de senha cheia; pedido descartado.")
        );
    }

    @Override
    public void request(Email email) {
        Objects.requireNonNull(email, "Email nao pode ser nulo.");

        executor.execute(() -> {
            try {
                delegate.request(email);
            } catch (RuntimeException failure) {
                // Sem o e-mail no log: e dado pessoal.
                log.error("Falha ao processar pedido de redefinicao de senha.", failure);
            }
        });
    }

    @Override
    public void close() throws InterruptedException {
        executor.shutdown();

        if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
            executor.shutdownNow();
        }
    }
}
