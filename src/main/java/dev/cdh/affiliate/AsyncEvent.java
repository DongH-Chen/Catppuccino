package dev.cdh.affiliate;

import javax.swing.SwingUtilities;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * A small asynchronous event channel for UI-driven pet events.
 *
 * <p>Publishing never invokes subscribers on the caller's stack. Delivery is queued on Swing's single event-dispatch
 * thread, so completion is asynchronous without creating worker threads or an executor. The returned future completes
 * after every subscriber has handled the event, or exceptionally if a subscriber fails.
 */
public final class AsyncEvent<T> {
    private final List<Consumer<? super T>> subscribers = new CopyOnWriteArrayList<>();

    public void subscribe(Consumer<? super T> subscriber) {
        subscribers.add(Objects.requireNonNull(subscriber, "subscriber"));
    }

    /**
     * Queues {@code event} for asynchronous delivery on the Swing event-dispatch thread.
     *
     * @return a future completed with the event after all subscribers have run
     */
    public CompletableFuture<T> publish(T event) {
        Objects.requireNonNull(event, "event");
        CompletableFuture<T> completion = new CompletableFuture<>();
        SwingUtilities.invokeLater(() -> {
            Throwable failure = null;
            for (Consumer<? super T> subscriber : subscribers) {
                try {
                    subscriber.accept(event);
                } catch (Throwable error) {
                    if (failure == null) {
                        failure = error;
                    } else {
                        failure.addSuppressed(error);
                    }
                }
            }
            if (failure == null) {
                completion.complete(event);
            } else {
                completion.completeExceptionally(failure);
            }
        });
        return completion;
    }
}
