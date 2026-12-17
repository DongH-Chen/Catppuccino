package dev.cdh.affiliate;

import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AsyncEventTest {

    @Test
    void publishReturnsBeforeSubscribersRunAndCompletesOnTheSwingEventThread() throws Exception {
        AsyncEvent<String> event = new AsyncEvent<>();
        AtomicBoolean subscriberRan = new AtomicBoolean();
        AtomicBoolean ranDuringPublishCall = new AtomicBoolean(true);
        AtomicBoolean ranOnEventDispatchThread = new AtomicBoolean();
        List<String> order = new CopyOnWriteArrayList<>();
        AtomicReference<CompletableFuture<String>> completion = new AtomicReference<>();

        event.subscribe(value -> {
            subscriberRan.set(true);
            ranOnEventDispatchThread.set(SwingUtilities.isEventDispatchThread());
            order.add("first:" + value);
        });
        event.subscribe(value -> order.add("second:" + value));

        // Publishing from the EDT guarantees the queued delivery cannot run until this block returns.
        SwingUtilities.invokeAndWait(() -> {
            completion.set(event.publish("kibble"));
            ranDuringPublishCall.set(subscriberRan.get());
        });

        assertFalse(ranDuringPublishCall.get(), "subscribers must not run synchronously inside publish");
        assertEquals("kibble", completion.get().get(2, TimeUnit.SECONDS));
        assertTrue(subscriberRan.get());
        assertTrue(ranOnEventDispatchThread.get(), "async delivery should stay on Swing's single UI thread");
        assertEquals(List.of("first:kibble", "second:kibble"), order);
    }

    @Test
    void failedSubscriberCompletesTheFutureExceptionallyButStillNotifiesLaterSubscribers() throws Exception {
        AsyncEvent<String> event = new AsyncEvent<>();
        AtomicBoolean secondRan = new AtomicBoolean();
        event.subscribe(value -> {
            throw new IllegalStateException("subscriber failed");
        });
        event.subscribe(value -> secondRan.set(true));

        CompletableFuture<String> completion = event.publish("meal");

        ExecutionException failure = assertThrows(
                ExecutionException.class, () -> completion.get(2, TimeUnit.SECONDS));
        assertInstanceOf(IllegalStateException.class, failure.getCause());
        assertTrue(secondRan.get());
    }
}
