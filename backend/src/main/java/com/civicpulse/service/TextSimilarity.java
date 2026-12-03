package com.civicpulse.service;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Word-overlap (Jaccard) similarity between two texts. Simple, fast, easy to explain. */
public final class TextSimilarity {
    private static final Set<String> STOP = Set.of("the", "and", "for", "are", "was", "not", "has", "have",
            "with", "this", "that", "from", "there", "its", "our", "very", "been", "but", "you");

    private TextSimilarity() {}

    static Set<String> tokens(String text) {
        if (text == null) return Set.of();
        return Arrays.stream(text.toLowerCase().split("[^\\p{L}\\p{N}]+"))
                .filter(w -> w.length() >= 3 && !STOP.contains(w))
                .collect(Collectors.toSet());
    }

    public static double jaccard(String a, String b) {
        Set<String> x = tokens(a), y = tokens(b);
        if (x.isEmpty() || y.isEmpty()) return 0;
        Set<String> common = new HashSet<>(x);
        common.retainAll(y);
        Set<String> all = new HashSet<>(x);
        all.addAll(y);
        return (double) common.size() / all.size();
    }
}
