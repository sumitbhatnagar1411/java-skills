# java-skills

> Production-grade Java 8 implementations of patterns, algorithms, and concurrency primitives — built while preparing for senior Java interviews at Citi and similar institutions.

This is not a cheatsheet repo. Every file is working, testable Java code with explicit complexity analysis and design rationale in the comments.

---

## What's here

| Package | What it demonstrates |
|---|---|
| `streams/StreamUtils.java` | Java 8 stream pipelines: flatMap, groupingBy, reduce, Optional, primitive streams — each solving a real problem that naive implementations get wrong |
| `patterns/DesignPatterns.java` | 7 GoF patterns in Java 8 idiom: Strategy as λ, Observer with Consumer, Builder with validation, Factory with EnumMap, Decorator, Singleton (enum + holder) |
| `oop/BankingDomain.java` | All 5 SOLID principles demonstrated through a realistic banking domain: immutable Money, segregated interfaces, fee calculator hierarchy, DI via constructor injection |
| `concurrency/ConcurrencyPatterns.java` | Thread-safe LRU cache (ReadWriteLock), sliding-window rate limiter, producer-consumer (BlockingQueue), async fan-out/fan-in (CompletableFuture), lock-free metrics (AtomicLong) |
| `algorithms/KaratAlgorithms.java` | The 5 patterns covering ~70% of Karat questions: frequency map, sliding window, two pointers, prefix sum, binary search on answer space |

---

## Design decisions worth noting

**Why `Money` stores `long amountCents` instead of `double`:**  
Floating point arithmetic is lossy. `0.1 + 0.2 != 0.3` in IEEE 754. Financial systems always store amounts as integer cents (or use `BigDecimal`). Using `double` for money is a known anti-pattern.

**Why `BankingDomain.AccountService` takes interfaces, not concrete classes:**  
Dependency Inversion Principle — the service doesn't know or care whether fees come from a `PercentageFee`, `FlatFee`, or a composed chain of both. It also makes the class fully testable with mocks: pass `amount -> Money.of(0, "USD")` as the fee calculator in tests.

**Why `LRUCache` uses `ReentrantReadWriteLock` instead of `synchronized`:**  
`synchronized` gives exclusive access to ALL operations including reads. `ReadWriteLock` allows concurrent readers — only writes are exclusive. In a read-heavy cache, this is a meaningful throughput improvement.

**Why `KaratAlgorithms.longestConsecutive` is O(n) despite a nested loop:**  
Each number is visited by the inner `while` loop at most once *across all outer iterations* — the `!set.contains(n-1)` guard ensures we only enter the inner loop at sequence starts. Total inner iterations across the entire run ≤ n.

**Why `NotificationFactory` uses `Map<Type, Supplier<Notification>>` instead of if/else:**  
Open/Closed Principle. Adding a new notification type means adding one line to the map — no existing code is modified. An if/else chain would need to be edited every time.

---

## Run locally

```bash
# Compile
javac -d out src/com/skills/**/*.java

# Run BankingDomain demo
java -cp out com.skills.oop.BankingDomain
```

No external dependencies. Java 8+.

---

## Complexity reference

| Algorithm | Time | Space | Pattern |
|---|---|---|---|
| `subdomainVisits` | O(n·d) ≈ O(n) | O(n·d) | Frequency map |
| `lengthOfLongestSubstring` | O(n) | O(alphabet) | Sliding window |
| `badgeAccess` | O(n log n) | O(n) | Sliding window on sorted |
| `twoSumSorted` | O(n) | O(1) | Two pointers |
| `threeSum` | O(n²) | O(1) | Sort + two pointers |
| `subarraySum` | O(n) | O(n) | Prefix sum + HashMap |
| `shipWithinDays` | O(n log S) | O(1) | Binary search on answer |
| `longestConsecutive` | O(n) | O(n) | HashSet + start-guard |

---

*Patterns studied: Java 8 Streams, SOLID, GoF Design Patterns, Concurrency, Karat interview patterns.*
