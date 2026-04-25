package com.skills.patterns;

import java.util.*;
import java.util.function.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * DesignPatterns — concise, Java-8-idiomatic implementations of the
 * 7 patterns most tested in senior Java interviews (Karat / Citi).
 *
 * Each pattern includes:
 *   - The problem it solves (one sentence)
 *   - A Java 8 idiomatic version
 *   - A comment on the trade-off vs the classic GoF approach
 */
public final class DesignPatterns {

    // ═══════════════════════════════════════════════════════════════════════
    // 1. STRATEGY — swap algorithms at runtime
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Java 8: a @FunctionalInterface IS a strategy.
     * No need for a class hierarchy — just pass a lambda.
     *
     * Trade-off vs classic: less boilerplate, but loses explicit naming
     * of strategies (harder to log/debug which strategy ran).
     */
    @FunctionalInterface
    public interface SortStrategy {
        void sort(int[] arr);
    }

    public static class Sorter {
        private SortStrategy strategy;

        public Sorter(SortStrategy strategy) {
            this.strategy = strategy;
        }

        public void setStrategy(SortStrategy strategy) {
            this.strategy = strategy;
        }

        public void sort(int[] arr) {
            Objects.requireNonNull(strategy, "Strategy not set");
            strategy.sort(arr);
        }
    }

    // Usage: new Sorter(Arrays::sort)  or  new Sorter(arr -> bubbleSort(arr))


    // ═══════════════════════════════════════════════════════════════════════
    // 2. OBSERVER — notify subscribers when state changes
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Java 8 version: subscribers are Consumer<T> lambdas — no interface
     * implementation required from the caller side.
     *
     * Thread-safe: CopyOnWriteArrayList allows concurrent reads
     * while rarely writing (registering/unregistering handlers).
     */
    public static class EventBus<T> {
        private final Map<String, List<Consumer<T>>> listeners =
                new ConcurrentHashMap<>();

        public void on(String event, Consumer<T> handler) {
            listeners.computeIfAbsent(event, k -> new CopyOnWriteArrayList<>())
                     .add(handler);
        }

        public void off(String event, Consumer<T> handler) {
            listeners.getOrDefault(event, Collections.emptyList())
                     .remove(handler);
        }

        public void emit(String event, T data) {
            listeners.getOrDefault(event, Collections.emptyList())
                     .forEach(h -> h.accept(data));
        }
    }

    // Usage:
    // EventBus<User> bus = new EventBus<>();
    // bus.on("login", user -> auditService.log(user));
    // bus.on("login", user -> emailService.sendWelcome(user));
    // bus.emit("login", currentUser);


    // ═══════════════════════════════════════════════════════════════════════
    // 3. BUILDER — fluent construction of complex immutable objects
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Demonstrates: immutability, validation in build(), method chaining.
     * Use when: 4+ constructor params, or many optional fields.
     * Real alternative: Lombok @Builder generates this automatically.
     */
    public static final class HttpRequest {
        private final String method;
        private final String url;
        private final Map<String, String> headers;
        private final String body;
        private final int timeoutMs;

        private HttpRequest(Builder b) {
            this.method    = b.method;
            this.url       = b.url;
            this.headers   = Collections.unmodifiableMap(new HashMap<>(b.headers));
            this.body      = b.body;
            this.timeoutMs = b.timeoutMs;
        }

        public static class Builder {
            private String method = "GET";
            private String url;
            private final Map<String, String> headers = new HashMap<>();
            private String body;
            private int timeoutMs = 5000;

            public Builder url(String url)                         { this.url = url; return this; }
            public Builder method(String method)                   { this.method = method; return this; }
            public Builder header(String key, String value)        { headers.put(key, value); return this; }
            public Builder body(String body)                       { this.body = body; return this; }
            public Builder timeoutMs(int ms)                       { this.timeoutMs = ms; return this; }

            public HttpRequest build() {
                Objects.requireNonNull(url, "url is required");
                if (timeoutMs <= 0) throw new IllegalArgumentException("timeout must be > 0");
                return new HttpRequest(this);
            }
        }

        // getters omitted for brevity
        @Override public String toString() {
            return method + " " + url + " (timeout=" + timeoutMs + "ms, headers=" + headers + ")";
        }
    }

    // Usage:
    // HttpRequest req = new HttpRequest.Builder()
    //     .url("https://api.example.com/users")
    //     .method("POST")
    //     .header("Content-Type", "application/json")
    //     .body("{\"name\":\"Alice\"}")
    //     .timeoutMs(3000)
    //     .build();


    // ═══════════════════════════════════════════════════════════════════════
    // 4. SINGLETON — exactly one instance, thread-safe
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Enum singleton: thread-safe by JVM spec, serialization-safe,
     * reflection-safe. Best practice over double-checked locking.
     *
     * Trade-off: can't extend a class (enums can't extend), can't be lazy
     * (instance created when class loads). For lazy: use holder pattern below.
     */
    public enum AppConfig {
        INSTANCE;

        private final Map<String, String> properties = new ConcurrentHashMap<>();

        public String get(String key) { return properties.getOrDefault(key, ""); }
        public void   set(String key, String value) { properties.put(key, value); }
    }

    /**
     * Lazy holder pattern: instance created only when getInstance() first called.
     * Thread-safe without synchronization — JVM class loading is inherently atomic.
     */
    public static class MetricsCollector {
        private final AtomicLong requestCount = new AtomicLong(0);

        private MetricsCollector() {}

        private static class Holder {
            static final MetricsCollector INSTANCE = new MetricsCollector();
        }

        public static MetricsCollector getInstance() { return Holder.INSTANCE; }
        public long incrementAndGet()                { return requestCount.incrementAndGet(); }
        public long getCount()                       { return requestCount.get(); }
    }


    // ═══════════════════════════════════════════════════════════════════════
    // 5. DECORATOR — add behaviour without subclassing
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Wraps an existing object to extend its behaviour at runtime.
     * Composable: wrap multiple decorators around each other.
     * Real-world in Java: BufferedReader(new FileReader(...)), 
     *   Java I/O streams are all decorators.
     */
    public interface DataProcessor {
        String process(String data);
    }

    public static class RawProcessor implements DataProcessor {
        @Override public String process(String data) { return data; }
    }

    public static class TrimDecorator implements DataProcessor {
        private final DataProcessor wrapped;
        public TrimDecorator(DataProcessor p) { this.wrapped = p; }
        @Override public String process(String data) {
            return wrapped.process(data.trim());  // adds trim, delegates rest
        }
    }

    public static class UpperCaseDecorator implements DataProcessor {
        private final DataProcessor wrapped;
        public UpperCaseDecorator(DataProcessor p) { this.wrapped = p; }
        @Override public String process(String data) {
            return wrapped.process(data).toUpperCase();
        }
    }

    public static class LoggingDecorator implements DataProcessor {
        private final DataProcessor wrapped;
        private final List<String> log = new ArrayList<>();

        public LoggingDecorator(DataProcessor p) { this.wrapped = p; }
        @Override public String process(String data) {
            String result = wrapped.process(data);
            log.add("processed: [" + data + "] → [" + result + "]");
            return result;
        }
        public List<String> getLog() { return Collections.unmodifiableList(log); }
    }

    // Usage — stack decorators:
    // DataProcessor pipeline = new LoggingDecorator(
    //     new UpperCaseDecorator(
    //         new TrimDecorator(new RawProcessor())));
    // pipeline.process("  hello world  "); // → "HELLO WORLD", logged


    // ═══════════════════════════════════════════════════════════════════════
    // 6. FACTORY — decouple creation from usage
    // ═══════════════════════════════════════════════════════════════════════

    public interface Notification {
        void send(String recipient, String message);
    }

    public enum NotificationType { EMAIL, SMS, PUSH }

    /**
     * Java 8 factory using a Map<Type, Supplier<Notification>>.
     * Adding a new type: one line in the map — no if/else chain to modify.
     * Respects Open/Closed principle.
     */
    public static class NotificationFactory {
        private static final Map<NotificationType, Supplier<Notification>> registry
                = new EnumMap<>(NotificationType.class);

        static {
            registry.put(NotificationType.EMAIL, () -> (r, m) ->
                    System.out.println("EMAIL to " + r + ": " + m));
            registry.put(NotificationType.SMS,   () -> (r, m) ->
                    System.out.println("SMS to "   + r + ": " + m));
            registry.put(NotificationType.PUSH,  () -> (r, m) ->
                    System.out.println("PUSH to "  + r + ": " + m));
        }

        public static Notification create(NotificationType type) {
            Supplier<Notification> supplier = registry.get(type);
            if (supplier == null)
                throw new IllegalArgumentException("Unknown type: " + type);
            return supplier.get();
        }
    }


    // ═══════════════════════════════════════════════════════════════════════
    // 7. TEMPLATE METHOD — define skeleton, let subclasses fill steps
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Classic pattern: abstract class defines the algorithm skeleton.
     * Java 8 alternative: pass step implementations as lambdas (shown below).
     *
     * Real-world: Spring's JdbcTemplate, RestTemplate — you provide the
     * query/callback; the framework handles connection lifecycle.
     */
    public abstract static class ReportGenerator {
        // Template method — final so subclasses can't reorder steps
        public final String generate(List<String> data) {
            String filtered  = filter(data);
            String formatted = format(filtered);
            return addHeader() + formatted + addFooter();
        }
        protected abstract String filter(List<String> data);
        protected abstract String format(String data);
        protected String addHeader() { return "=== REPORT ===\n"; }
        protected String addFooter() { return "\n=============="; }
    }

    /**
     * Java 8 version: pass steps as Function parameters.
     * More flexible — compose at call site without creating subclasses.
     */
    public static String generateReport(
            List<String> data,
            Function<List<String>, String> filter,
            Function<String, String> format) {
        return "=== REPORT ===\n"
                + format.apply(filter.apply(data))
                + "\n==============";
    }

    // Usage:
    // generateReport(
    //     rawData,
    //     lines -> lines.stream().filter(l -> !l.isBlank()).collect(joining("\n")),
    //     content -> content.toUpperCase()
    // );
}
