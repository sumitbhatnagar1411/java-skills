package com.skills.streams;

import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/**
 * StreamUtils — production-grade stream utilities built on Java 8.
 *
 * Each method solves a real problem that naive implementations get wrong.
 * Designed to show: flatMap, groupingBy, reduce, Optional chaining,
 * primitive streams, and lazy evaluation — all in working, testable code.
 *
 * @author  [Your Name]
 * @version 1.0
 */
public final class StreamUtils {

    private StreamUtils() {} // utility class — no instantiation

    // ── 1. FREQUENCY MAP ──────────────────────────────────────────────────

    /**
     * Counts occurrences of each element in O(n) time.
     *
     * Naive mistake: nested loops O(n²).
     * This solution: single pass, groupingBy + counting downstream.
     *
     * @param items any list of T
     * @return map of element → count, sorted by count descending
     */
    public static <T> LinkedHashMap<T, Long> frequencyMap(List<T> items) {
        return items.stream()
                .collect(Collectors.groupingBy(
                        Function.identity(),
                        Collectors.counting()
                ))
                .entrySet().stream()
                .sorted(Map.Entry.<T, Long>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }

    // ── 2. GROUP ANAGRAMS ─────────────────────────────────────────────────

    /**
     * Groups words that are anagrams of each other.
     *
     * Key insight: two words are anagrams iff their sorted characters
     * are identical. Sort-as-key runs in O(n · k·log k) — no O(n²) comparison.
     *
     * @param words list of lowercase strings
     * @return list of anagram groups
     */
    public static List<List<String>> groupAnagrams(List<String> words) {
        return new ArrayList<>(
                words.stream()
                        .collect(Collectors.groupingBy(w -> {
                            char[] ch = w.toCharArray();
                            Arrays.sort(ch);
                            return new String(ch); // canonical key
                        }))
                        .values()
        );
    }

    // ── 3. SAFE FLAT MAP ──────────────────────────────────────────────────

    /**
     * Flattens a list of nullable lists into a single deduplicated stream.
     *
     * Handles: null lists inside the outer list, empty lists, duplicates.
     * Shows: Objects::nonNull guard, flatMap, distinct, sorted pipeline.
     *
     * @param lists possibly-null inner lists
     * @return sorted, distinct flat list
     */
    public static <T extends Comparable<T>> List<T> safeFlatten(
            List<List<T>> lists) {
        return lists.stream()
                .filter(Objects::nonNull)           // guard null inner lists
                .flatMap(Collection::stream)
                .filter(Objects::nonNull)           // guard null elements
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    // ── 4. TOP-K ELEMENTS ─────────────────────────────────────────────────

    /**
     * Returns the top-k most frequent elements.
     *
     * Two-stage pipeline: frequency map → sort by count desc → limit.
     * Time: O(n log n). For large n with small k, a min-heap gives O(n log k).
     *
     * @param items source list
     * @param k     number of top results
     * @return list of at most k most-frequent elements
     */
    public static <T> List<T> topK(List<T> items, int k) {
        if (k <= 0) return Collections.emptyList();
        return items.stream()
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<T, Long>comparingByValue().reversed())
                .limit(k)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    // ── 5. PARTITION AND TRANSFORM ────────────────────────────────────────

    /**
     * Splits a stream by predicate, transforms each partition differently.
     *
     * Shows: partitioningBy, downstream mapping, Optional chaining.
     * Real-world: separate valid/invalid records and process each path.
     *
     * @param items     source
     * @param predicate split condition
     * @param ifTrue    transform applied to matching elements
     * @param ifFalse   transform applied to non-matching elements
     * @return merged list: transformed trues first, then transformed falses
     */
    public static <T, R> List<R> partitionAndTransform(
            List<T> items,
            Predicate<T> predicate,
            Function<T, R> ifTrue,
            Function<T, R> ifFalse) {

        Map<Boolean, List<T>> partitioned = items.stream()
                .collect(Collectors.partitioningBy(predicate));

        List<R> result = new ArrayList<>();
        partitioned.get(true).stream().map(ifTrue).forEach(result::add);
        partitioned.get(false).stream().map(ifFalse).forEach(result::add);
        return result;
    }

    // ── 6. SLIDING WINDOW MAX (streams where appropriate) ────────────────

    /**
     * Returns the maximum value in each sliding window of size k.
     *
     * NOTE: this intentionally uses IntStream.range for index-based access —
     * demonstrating the judgment to know when streams fit and when they don't.
     * A deque-based O(n) solution exists; this is O(n·k) — explicitly noted.
     *
     * @param nums array of integers
     * @param k    window size
     * @return list of window maxima
     */
    public static List<Integer> slidingWindowMax(int[] nums, int k) {
        if (nums == null || nums.length == 0 || k <= 0) return Collections.emptyList();
        // O(n·k) — acceptable for small k; for large k use ArrayDeque O(n)
        return IntStream.rangeClosed(0, nums.length - k)
                .mapToObj(i -> Arrays.stream(nums, i, i + k).max().getAsInt())
                .collect(Collectors.toList());
    }

    // ── 7. PARSE AND AGGREGATE CSV-STYLE RECORDS ─────────────────────────

    /**
     * Parses "name:score" records and returns name → total score map,
     * sorted by score descending.
     *
     * Shows: map + split, toMap with merge function (handles duplicate names),
     * then a second stream pass to sort the result.
     *
     * @param records list of "name:score" strings
     * @return sorted map of name → aggregated score
     */
    public static LinkedHashMap<String, Integer> aggregateScores(
            List<String> records) {
        return records.stream()
                .map(r -> r.split(":"))
                .filter(parts -> parts.length == 2)
                .collect(Collectors.toMap(
                        p -> p[0].trim(),
                        p -> Integer.parseInt(p[1].trim()),
                        Integer::sum                  // merge duplicate names
                ))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }

    // ── 8. OPTIONAL CHAIN UTILITY ─────────────────────────────────────────

    /**
     * Safely navigates a chain of nullable getters without NPE.
     *
     * Shows: Optional.ofNullable → map chain → orElse.
     * Real-world: user?.address?.city?.zipCode
     *
     * @param supplier  root value producer (may return null)
     * @param mappers   chain of nullable transformations
     * @param fallback  value if any step returns null
     */
    @SafeVarargs
    public static <T> T safeChain(
            Supplier<T> supplier,
            Function<T, T>... mappers) {
        Optional<T> opt = Optional.ofNullable(supplier.get());
        for (Function<T, T> mapper : mappers) {
            opt = opt.map(mapper);
        }
        return opt.orElse(null);
    }
}
