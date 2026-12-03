package com.civicpulse;

import com.civicpulse.service.TextSimilarity;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TextSimilarityTest {
    @Test
    void identicalTextsScoreOne() {
        assertEquals(1.0, TextSimilarity.jaccard("Deep pothole near bus stop", "deep pothole near bus stop"), 1e-9);
    }

    @Test
    void similarComplaintsPassTheDuplicateThreshold() {
        double s = TextSimilarity.jaccard(
                "Deep pothole near bus stop. Big pothole causing accidents, urgent repair needed",
                "Pothole near bus stop. Big hole causing accidents");
        assertTrue(s >= 0.30, "score was " + s);
    }

    @Test
    void unrelatedComplaintsScoreLow() {
        assertTrue(TextSimilarity.jaccard("Garbage not collected for a week", "Street light broken at night") < 0.30);
    }

    @Test
    void emptyOrNullIsZero() {
        assertEquals(0.0, TextSimilarity.jaccard("", "pothole"));
        assertEquals(0.0, TextSimilarity.jaccard(null, null));
    }
}
