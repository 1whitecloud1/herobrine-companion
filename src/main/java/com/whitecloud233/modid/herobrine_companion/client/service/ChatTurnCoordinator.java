package com.whitecloud233.modid.herobrine_companion.client.service;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;

public final class ChatTurnCoordinator<K> {
    public static final class Ticket extends CompletableFuture<String> {
        private boolean committing;
        private boolean committed;
        private Runnable deliveryCheck = () -> { };

        public synchronized void guardDelivery(Runnable check) { deliveryCheck = Objects.requireNonNull(check); }
        private synchronized void checkDelivery() { checkActive(); deliveryCheck.run(); }

        @Override
        public synchronized boolean cancel(boolean interrupt) {
            return !committing && !committed && super.cancel(interrupt);
        }

        public synchronized void checkActive() {
            if (isDone()) throw new CancellationException("Chat request is no longer active");
        }

        public synchronized void commit(Commit action) throws Exception {
            checkActive();
            committing = true;
            try {
                action.run();
                committed = true;
            } finally { committing = false; }
        }
    }

    @FunctionalInterface public interface Commit { void run() throws Exception; }

    private record Identity<K>(K key, UUID requestId) { }
    private record Job<K>(K key, UUID requestId, String signature, boolean retain, Ticket result, Function<Ticket, CompletableFuture<String>> action) { }

    private final Executor owner;
    private final int capacity;
    private final Map<K, ArrayDeque<Job<K>>> queues = new HashMap<>();
    private final LinkedHashMap<Identity<K>, Job<K>> requests = new LinkedHashMap<>();

    public ChatTurnCoordinator(Executor owner, int capacity) {
        this.owner = Objects.requireNonNull(owner);
        this.capacity = capacity;
    }

    public synchronized Ticket submit(K key, UUID requestId, String signature,
                                      Function<Ticket, CompletableFuture<String>> action) {
        return submit(key, requestId, signature, true, action);
    }

    public synchronized Ticket submit(K key, UUID requestId, String signature, boolean retain,
                                      Function<Ticket, CompletableFuture<String>> action) {
        Identity<K> identity = new Identity<>(key, requestId);
        Job<K> previous = requests.get(identity);
        if (previous != null) {
            if (previous.signature().equals(signature)) return previous.result();
            return failed("REQUEST_CONFLICT");
        }
        ArrayDeque<Job<K>> queue = queues.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        if (queue.size() >= capacity) return failed("BUSY");
        Job<K> job = new Job<>(key, requestId, signature, retain, new Ticket(), action);
        queue.addLast(job);
        requests.put(identity, job);
        trimRequests();
        if (queue.size() == 1) owner.execute(() -> start(job));
        return job.result();
    }

    public synchronized void clear() {
        for (Job<K> job : requests.values()) job.result().cancel(false);
        queues.clear();
        requests.clear();
    }

    private void start(Job<K> job) {
        CompletableFuture<String> work;
        try {
            job.result().checkActive();
            work = job.action().apply(job.result());
        } catch (Exception error) {
            finish(job, null, error);
            return;
        }
        work.whenComplete((reply, error) -> owner.execute(() -> finish(job, reply, error)));
        job.result().whenComplete((reply, error) -> {
            if (error != null && !work.isDone()) {
                // A cancelled automatic line must release the queue for the player's next message.
                work.cancel(false);
                owner.execute(() -> finish(job, null, error));
            }
        });
    }

    private synchronized void finish(Job<K> job, String reply, Throwable error) {
        if (error == null) {
            try { job.result().checkDelivery(); job.result().complete(reply); }
            catch (Exception invalid) { job.result().completeExceptionally(invalid); }
        } else job.result().completeExceptionally(error);
        job.result().guardDelivery(() -> { });
        if (!job.retain()) requests.remove(new Identity<>(job.key(), job.requestId()), job);
        ArrayDeque<Job<K>> queue = queues.get(job.key());
        if (queue == null || queue.peekFirst() != job) return;
        queue.removeFirst();
        if (queue.isEmpty()) queues.remove(job.key());
        else {
            Job<K> next = queue.peekFirst();
            owner.execute(() -> start(next));
        }
        trimRequests();
    }

    private void trimRequests() {
        var iterator = requests.entrySet().iterator();
        while (requests.size() > 128 && iterator.hasNext()) {
            if (iterator.next().getValue().result().isDone()) iterator.remove();
        }
    }

    private static Ticket failed(String code) {
        Ticket result = new Ticket();
        result.completeExceptionally(new IllegalStateException(code));
        return result;
    }
}
