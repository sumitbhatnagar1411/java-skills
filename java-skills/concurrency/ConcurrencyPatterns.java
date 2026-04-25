package com.skills.concurrency;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;
import java.util.function.*;

/**
 * ConcurrencyPatterns — thread-safe implementations of data structures
 * and patterns that come up in senior Java/Citi interviews.
 *
 * Each implementation calls out: the threading guarantee, why naive
 * approaches fail, and the Java API that makes it clean.
 */
public final class ConcurrencyPatterns {

    // ═══════════════════════════════════════════════════════════════════════
    // 1. THREAD-SAFE LRU CACHE
    // Combines LinkedHashMap (access-order) with read-write lock.
    // Reads are concurrent; writes (eviction, put) are exclusive.
    // ═══════════════════════════════════════════════════════════════════════

    public static class LRUCache<K, V> {
        private final int capacity;
        private final LinkedHashMap<K, V> cache;
        private final ReadWriteLock lock = new ReentrantReadWriteLock();

        public LRUCache(int capacity) {
            this.capacity = capacity;
            // accessOrder=true: get() moves entry to tail (most recently used)
            this.cache = new LinkedHashMap<>(capacity, 0.75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                    return size() > LRUCache.this.capacity;
                }
            };
        }

        public Optional<V> get(K key) {
            lock.readLock().lock();
            try {
                return Optional.ofNullable(cache.get(key));
            } finally {
                lock.readLock().unlock(); // ALWAYS in finally
            }
        }

        public void put(K key, V value) {
            lock.writeLock().lock();
            try {
                cache.put(key, value);
            } finally {
                lock.writeLock().unlock();
            }
        }

        public int size() {
            lock.readLock().lock();
            try { return cache.size(); }
            finally { lock.readLock().unlock(); }
        }
    }


    // ═══════════════════════════════════════════════════════════════════════
    // 2. RATE LIMITER (sliding window)
    // Allows at most `maxRequests` per `windowMs` milliseconds.
    // Uses a ConcurrentLinkedQueue of timestamps — lock-free reads.
    // ═══════════════════════════════════════════════════════════════════════

    public static class RateLimiter {
        private final int    maxRequests;
        private final long   windowMs;
        private final ConcurrentLinkedQueue<Long> timestamps = new ConcurrentLinkedQueue<>();

        public RateLimiter(int maxRequests, long windowMs) {
            this.maxRequests = maxRequests;
            this.windowMs    = windowMs;
        }

        public synchronized boolean allowRequest() {
            long now = System.currentTimeMillis();
            long windowStart = now - windowMs;

            // evict timestamps outside current window
            while (!timestamps.isEmpty() && timestamps.peek() < windowStart) {
                timestamps.poll();
            }

            if (timestamps.size() < maxRequests) {
                timestamps.offer(now);
                return true;
            }
            return false; // rate limit exceeded
        }

        public int getRequestCount() { return timestamps.size(); }
    }


    // ═══════════════════════════════════════════════════════════════════════
    // 3. PRODUCER-CONSUMER with BlockingQueue
    // The canonical thread-safe handoff pattern.
    // BlockingQueue eliminates manual wait/notify.
    // ═══════════════════════════════════════════════════════════════════════

    public static class Pipeline<T> {
        private final BlockingQueue<T> queue;
        private final ExecutorService  producers;
        private final ExecutorService  consumers;
        private volatile boolean       running = true;

        public Pipeline(int queueCapacity, int numConsumers) {
            this.queue     = new LinkedBlockingQueue<>(queueCapacity);
            this.producers = Executors.newCachedThreadPool();
            this.consumers = Executors.newFixedThreadPool(numConsumers);
        }

        public void produce(Supplier<T> source) {
            producers.submit(() -> {
                while (running) {
                    try {
                        T item = source.get();
                        if (item == null) break;
                        queue.put(item); // blocks if queue full — backpressure
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            });
        }

        public void consume(Consumer<T> handler) {
            consumers.submit(() -> {
                while (running || !queue.isEmpty()) {
                    try {
                        T item = queue.poll(100, TimeUnit.MILLISECONDS);
                        if (item != null) handler.accept(item);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            });
        }

        public void shutdown() throws InterruptedException {
            running = false;
            producers.shutdown();
            producers.awaitTermination(5, TimeUnit.SECONDS);
            consumers.shutdown();
            consumers.awaitTermination(5, TimeUnit.SECONDS);
        }
    }


    // ═══════════════════════════════════════════════════════════════════════
    // 4. ASYNC WORKFLOW with CompletableFuture
    // Shows: supplyAsync, thenApply, thenCompose, allOf, exceptionally.
    // Pattern: fan-out (parallel fetches) → fan-in (combine results).
    // ═══════════════════════════════════════════════════════════════════════

    public static class AsyncWorkflow {
        private final ExecutorService executor;

        public AsyncWorkflow(int threads) {
            this.executor = Executors.newFixedThreadPool(threads);
        }

        /**
         * Enriches a user ID by fetching profile and orders in parallel,
         * then combining results. Total time = max(profileTime, ordersTime),
         * not profile + orders (sequential would be slower).
         */
        public CompletableFuture<Map<String, Object>> enrichUser(String userId) {
            CompletableFuture<String> profileFuture =
                CompletableFuture.supplyAsync(() -> fetchProfile(userId), executor);

            CompletableFuture<List<String>> ordersFuture =
                CompletableFuture.supplyAsync(() -> fetchOrders(userId), executor);

            return CompletableFuture.allOf(profileFuture, ordersFuture)
                    .thenApply(v -> {
                        Map<String, Object> result = new HashMap<>();
                        result.put("profile", profileFuture.join());
                        result.put("orders",  ordersFuture.join());
                        return result;
                    })
                    .exceptionally(ex -> {
                        Map<String, Object> fallback = new HashMap<>();
                        fallback.put("error", ex.getMessage());
                        return fallback;
                    });
        }

        // Simulated I/O
        private String       fetchProfile(String id) { return "Profile:" + id; }
        private List<String> fetchOrders(String id)  { return List.of("O1", "O2"); }

        public void shutdown() { executor.shutdown(); }
    }


    // ═══════════════════════════════════════════════════════════════════════
    // 5. ATOMIC COUNTER — lock-free thread safety
    // Shows when AtomicInteger beats synchronized for single-variable ops.
    // ═══════════════════════════════════════════════════════════════════════

    public static class MetricsTracker {
        private final AtomicLong   requestCount   = new AtomicLong();
        private final AtomicLong   errorCount     = new AtomicLong();
        private final AtomicLong   totalLatencyMs = new AtomicLong();

        public void recordRequest(long latencyMs) {
            requestCount.incrementAndGet();
            totalLatencyMs.addAndGet(latencyMs);
        }

        public void recordError() { errorCount.incrementAndGet(); }

        public double averageLatencyMs() {
            long count = requestCount.get();
            return count == 0 ? 0.0 : (double) totalLatencyMs.get() / count;
        }

        public double errorRate() {
            long count = requestCount.get();
            return count == 0 ? 0.0 : (double) errorCount.get() / count;
        }

        @Override public String toString() {
            return String.format("requests=%d errors=%d avgLatency=%.1fms errorRate=%.2f%%",
                    requestCount.get(), errorCount.get(),
                    averageLatencyMs(), errorRate() * 100);
        }
    }
}
