package com.whitecloud233.modid.herobrine_companion.client.companion;

import java.util.concurrent.*;

public final class CompanionIo {
    private static final ExecutorService EXECUTOR = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(32), task -> {
                Thread thread = new Thread(task, "Herobrine companion files");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());

    private CompanionIo() { }

    public static <T> CompletableFuture<T> submit(Callable<T> work) {
        try {
            return CompletableFuture.supplyAsync(() -> {
                try { return work.call(); }
                catch (Exception error) { throw new CompletionException(error); }
            }, EXECUTOR);
        } catch (RejectedExecutionException error) { return CompletableFuture.failedFuture(error); }
    }

    public static void flush() {
        try { EXECUTOR.submit(() -> { }).get(3, TimeUnit.SECONDS); }
        catch (InterruptedException error) { Thread.currentThread().interrupt(); }
        catch (ExecutionException | TimeoutException | RejectedExecutionException ignored) { }
    }
}
