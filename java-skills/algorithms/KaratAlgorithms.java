package com.skills.algorithms;

import java.util.*;

/**
 * KaratAlgorithms — the 5 two-pointer/sliding-window/hashmap patterns
 * that cover ~70% of Karat interview questions.
 *
 * Each solution includes:
 *   - Pattern name and why it applies
 *   - Complexity analysis (time AND space)
 *   - The key insight that makes the approach work
 *   - Edge cases handled
 */
public final class KaratAlgorithms {

    // ═══════════════════════════════════════════════════════════════════════
    // PATTERN 1 — FREQUENCY MAP
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Subdomain visit count (confirmed Karat question).
     *
     * Pattern: frequency map — aggregate counts by building all domain suffixes.
     * Key insight: "a.b.c.com" contributes to 4 keys; build them via index loop.
     *
     * Trap: split(".") is wrong — "." is a regex wildcard. Use split("\\.").
     *
     * Time: O(n · d) where d = max domain depth (bounded ~5, so effectively O(n))
     * Space: O(n · d)
     */
    public static List<String> subdomainVisits(String[] cpdomains) {
        Map<String, Integer> map = new HashMap<>();

        for (String cp : cpdomains) {
            int space = cp.indexOf(' ');
            int count = Integer.parseInt(cp.substring(0, space));
            String domain = cp.substring(space + 1);
            String[] parts = domain.split("\\."); // not split(".") — that's a trap

            for (int i = 0; i < parts.length; i++) {
                String sub = String.join(".", Arrays.copyOfRange(parts, i, parts.length));
                map.merge(sub, count, Integer::sum);
            }
        }

        List<String> result = new ArrayList<>();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            result.add(e.getValue() + " " + e.getKey());
        }
        return result;
    }


    // ═══════════════════════════════════════════════════════════════════════
    // PATTERN 2 — SLIDING WINDOW (variable size)
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Longest substring without repeating characters.
     *
     * Pattern: sliding window — expand right always, shrink left on violation.
     * Key insight: never reset; just slide. O(n) not O(n²).
     *
     * Time: O(n)   Space: O(min(n, alphabet))
     *
     * @param s input string
     * @return length of longest non-repeating substring
     */
    public static int lengthOfLongestSubstring(String s) {
        Map<Character, Integer> lastSeen = new HashMap<>();
        int best = 0;
        int lo   = 0;

        for (int hi = 0; hi < s.length(); hi++) {
            char c = s.charAt(hi);
            // if c was seen inside [lo, hi), jump lo past it
            if (lastSeen.containsKey(c) && lastSeen.get(c) >= lo) {
                lo = lastSeen.get(c) + 1;
            }
            lastSeen.put(c, hi);
            best = Math.max(best, hi - lo + 1);
        }
        return best;
    }

    /**
     * Badge access — employees badged in 3+ times within any 60-min window.
     * (Confirmed Karat question at multiple companies including Citi.)
     *
     * Pattern: sliding window on sorted timestamps per employee.
     * Key insight: convert HH:MM to total minutes; window size = hi - lo + 1.
     *
     * Time: O(n log n) due to sort   Space: O(n)
     */
    public static List<String> badgeAccess(String[][] records, int threshold, int windowMins) {
        Map<String, List<Integer>> timesByEmployee = new HashMap<>();

        for (String[] r : records) {
            String[] t    = r[1].split(":");
            int      mins = Integer.parseInt(t[0]) * 60 + Integer.parseInt(t[1]);
            timesByEmployee.computeIfAbsent(r[0], k -> new ArrayList<>()).add(mins);
        }

        List<String> result = new ArrayList<>();
        for (Map.Entry<String, List<Integer>> entry : timesByEmployee.entrySet()) {
            List<Integer> times = entry.getValue();
            Collections.sort(times);

            int lo = 0;
            for (int hi = 0; hi < times.size(); hi++) {
                // shrink window until span < windowMins
                while (times.get(hi) - times.get(lo) >= windowMins) lo++;
                if (hi - lo + 1 >= threshold) {
                    result.add(entry.getKey());
                    break; // found — no need to continue for this employee
                }
            }
        }
        return result;
    }


    // ═══════════════════════════════════════════════════════════════════════
    // PATTERN 3 — TWO POINTERS (opposite ends)
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Two Sum II — sorted array, O(1) space.
     *
     * Pattern: two pointers from opposite ends.
     * Key insight: sorted → if sum too small move lo right, too big move hi left.
     * Never need HashMap (that's O(n) space) when array is sorted.
     *
     * Time: O(n)   Space: O(1)
     */
    public static int[] twoSumSorted(int[] numbers, int target) {
        int lo = 0, hi = numbers.length - 1;
        while (lo < hi) {
            int sum = numbers[lo] + numbers[hi];
            if      (sum == target) return new int[]{lo + 1, hi + 1}; // 1-indexed
            else if (sum < target)  lo++;
            else                    hi--;
        }
        return new int[]{}; // no solution (problem guarantees one exists)
    }

    /**
     * 3Sum — all unique triplets summing to zero.
     *
     * Pattern: sort + fix one element + two pointers on the rest.
     * Key insight: sorting enables both two-pointer AND duplicate skipping.
     *
     * Time: O(n²)   Space: O(1) excluding output
     *
     * Tricky part: skip duplicates at two levels —
     *   outer (skip same i) AND inner (skip same lo/hi after finding triplet).
     */
    public static List<List<Integer>> threeSum(int[] nums) {
        Arrays.sort(nums);
        List<List<Integer>> result = new ArrayList<>();

        for (int i = 0; i < nums.length - 2; i++) {
            if (i > 0 && nums[i] == nums[i - 1]) continue; // skip outer duplicates
            if (nums[i] > 0) break;                          // sorted: no triplet possible

            int lo = i + 1, hi = nums.length - 1;
            while (lo < hi) {
                int sum = nums[i] + nums[lo] + nums[hi];
                if (sum == 0) {
                    result.add(Arrays.asList(nums[i], nums[lo], nums[hi]));
                    while (lo < hi && nums[lo] == nums[lo + 1]) lo++; // skip inner dups
                    while (lo < hi && nums[hi] == nums[hi - 1]) hi--;
                    lo++; hi--;
                } else if (sum < 0) lo++;
                else                hi--;
            }
        }
        return result;
    }


    // ═══════════════════════════════════════════════════════════════════════
    // PATTERN 4 — PREFIX SUM
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Subarray sum equals k.
     *
     * Pattern: prefix sum + HashMap.
     * Key insight: if prefix[j] - prefix[i] == k, then subarray [i+1..j] sums to k.
     *   → we need prefix[j] - k to exist in the map.
     * Seed map with (0, 1) to handle subarrays starting at index 0.
     *
     * Time: O(n)   Space: O(n)
     *
     * Why not O(n²)? We check existence in O(1) via HashMap instead of
     * re-summing each subarray.
     */
    public static int subarraySum(int[] nums, int k) {
        Map<Integer, Integer> prefixCounts = new HashMap<>();
        prefixCounts.put(0, 1); // critical seed — don't forget this

        int sum = 0, count = 0;
        for (int n : nums) {
            sum += n;
            count += prefixCounts.getOrDefault(sum - k, 0);
            prefixCounts.merge(sum, 1, Integer::sum);
        }
        return count;
    }


    // ═══════════════════════════════════════════════════════════════════════
    // PATTERN 5 — BINARY SEARCH (on answer space)
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Find minimum capacity to ship packages within D days.
     *
     * Pattern: binary search on the ANSWER (capacity), not on an array.
     * Key insight: if capacity C works, any C' > C also works → monotone → binary search.
     * Search space: [max(weights), sum(weights)].
     *
     * Time: O(n log(sum))   Space: O(1)
     *
     * The overflow-safe midpoint: lo + (hi - lo) / 2 (not (lo+hi)/2).
     */
    public static int shipWithinDays(int[] weights, int days) {
        int lo = Arrays.stream(weights).max().getAsInt(); // min viable capacity
        int hi = Arrays.stream(weights).sum();             // worst case: all in 1 day

        while (lo < hi) {
            int mid = lo + (hi - lo) / 2; // overflow-safe — say this in interviews
            if (canShip(weights, days, mid)) hi = mid;
            else                             lo = mid + 1;
        }
        return lo;
    }

    private static boolean canShip(int[] weights, int days, int capacity) {
        int daysNeeded = 1, current = 0;
        for (int w : weights) {
            if (current + w > capacity) { daysNeeded++; current = 0; }
            current += w;
        }
        return daysNeeded <= days;
    }


    // ═══════════════════════════════════════════════════════════════════════
    // BONUS — LONGEST CONSECUTIVE SEQUENCE
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Longest consecutive sequence — O(n) despite a nested while loop.
     *
     * Pattern: HashSet + "start of sequence" guard.
     * Key insight: only start counting from n where (n-1) is NOT in the set.
     * This ensures each number is visited by the inner while loop AT MOST ONCE
     * across all outer iterations — total inner iterations = n → O(n).
     *
     * Why not sort? Sorting is O(n log n). HashSet gives O(n).
     *
     * Time: O(n)   Space: O(n)
     */
    public static int longestConsecutive(int[] nums) {
        Set<Integer> set = new HashSet<>();
        for (int n : nums) set.add(n);

        int best = 0;
        for (int n : set) {
            if (!set.contains(n - 1)) {   // only start of a sequence
                int current = n, len = 1;
                while (set.contains(current + 1)) { current++; len++; }
                best = Math.max(best, len);
            }
        }
        return best;
    }
}
