/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL-2.0-or-later. */
package net.sf.freecol.common.resources;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** One bounded, shared worker for image work. Never runs rejected work on its caller. */
public final class ImagePreparationService implements AutoCloseable {
    public static final int VISIBLE = 0;
    public static final int PREFETCH = 10;
    private static final ImagePreparationService SHARED = new ImagePreparationService(96);
    private final Map<Object, Job<?>> pending = new HashMap<>();
    private final ThreadPoolExecutor executor;
    private final int limit;
    private long sequence;

    public static ImagePreparationService shared() { return SHARED; }

    public ImagePreparationService(int limit) {
        if (limit < 1) throw new IllegalArgumentException("At least one pending image must be allowed");
        this.limit = limit;
        executor = new ThreadPoolExecutor(1, 1, 20, TimeUnit.SECONDS,
            new PriorityBlockingQueue<>(), runnable -> {
                Thread thread = new Thread(runnable, "FreeCol-Image preparation");
                thread.setDaemon(true);
                thread.setPriority(Thread.NORM_PRIORITY - 1);
                return thread;
            });
        executor.allowCoreThreadTimeOut(true);
    }

    /** Identical pending keys share a future; visible work promotes queued prefetch. */
    @SuppressWarnings("unchecked")
    public <T> CompletableFuture<T> submit(Object key, int priority,
            BooleanSupplier current, Callable<T> work) {
        Job<?> evicted = null;
        CompletableFuture<T> result;
        synchronized (this) {
            Job<?> existing = pending.get(key);
            if (existing != null) {
                if (priority < existing.priority && executor.getQueue().remove(existing)) {
                    existing.priority = priority;
                    executor.getQueue().offer(existing);
                }
                return (CompletableFuture<T>) existing.future;
            }
            if (pending.size() >= limit && priority == VISIBLE) {
                for (Runnable runnable : executor.getQueue()) {
                    Job<?> candidate = (Job<?>) runnable;
                    if (candidate.priority > priority
                            && (evicted == null || candidate.order > evicted.order)) evicted = candidate;
                }
                if (evicted != null && executor.getQueue().remove(evicted)) pending.remove(evicted.key);
                else evicted = null;
            }
            if (pending.size() >= limit || executor.isShutdown()) {
                return CompletableFuture.failedFuture(new RejectedExecutionException("Image preparation queue is full or closed"));
            }
            Job<T> job = new Job<>(key, priority, sequence++, current, work);
            pending.put(key, job);
            executor.execute(job);
            result = job.future;
        }
        if (evicted != null) evicted.future.completeExceptionally(new CancellationException("Visible work replaced prefetch"));
        return result;
    }

    public synchronized boolean isIdle() { return pending.isEmpty(); }
    public synchronized int getPendingCount() { return pending.size(); }

    private final class Job<T> implements Runnable, Comparable<Job<?>> {
        final Object key;
        final long order;
        final BooleanSupplier current;
        final Callable<T> work;
        final CompletableFuture<T> future = new CompletableFuture<>();
        int priority;
        Job(Object key, int priority, long order, BooleanSupplier current, Callable<T> work) {
            this.key = key; this.priority = priority; this.order = order;
            this.current = current; this.work = work;
        }
        public int compareTo(Job<?> other) {
            int p = Integer.compare(priority, other.priority);
            return p != 0 ? p : Long.compare(order, other.order);
        }
        public void run() {
            T value = null; Throwable failure = null;
            try {
                if (!current.getAsBoolean()) throw new CancellationException("Obsolete image request");
                value = work.call();
                if (!current.getAsBoolean()) throw new CancellationException("Obsolete image result");
            } catch (Throwable ex) { failure = ex; }
            synchronized (ImagePreparationService.this) { pending.remove(key, this); }
            if (failure == null) future.complete(value);
            else future.completeExceptionally(failure);
        }
    }

    @Override public void close() {
        Job<?>[] abandoned;
        synchronized (this) {
            executor.shutdownNow();
            abandoned = pending.values().toArray(new Job<?>[0]);
            pending.clear();
        }
        for (Job<?> job : abandoned) job.future.completeExceptionally(new CancellationException("Preparation stopped"));
    }
}
