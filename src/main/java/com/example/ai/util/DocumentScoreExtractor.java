package com.example.ai.util;

import org.springframework.ai.document.Document;

public final class DocumentScoreExtractor {

    private DocumentScoreExtractor() {
    }

    public static double extractVectorScore(Document doc) {
        Object dist = doc.getMetadata().get("distance");
        double distance = dist instanceof Number n ? n.doubleValue() : 0.0;
        return Math.max(0.0, 1.0 - distance / 2.0);
    }

    public static double extractBm25Score(Document doc) {
        Object s = doc.getMetadata().get("bm25_score");
        return s instanceof Number n ? n.doubleValue() : 0.0;
    }

    public static double extractFusionScore(Document doc) {
        Object rrf = doc.getMetadata().get("rrf_score");
        if (rrf instanceof Number n) return n.doubleValue();
        Object fusion = doc.getMetadata().get("fusion_score");
        return fusion instanceof Number n ? n.doubleValue() : 0.0;
    }

    public static double extractScore(Document doc) {
        Object rrf = doc.getMetadata().get("rrf_score");
        if (rrf instanceof Number n) return n.doubleValue();
        Object fusion = doc.getMetadata().get("fusion_score");
        if (fusion instanceof Number n) return n.doubleValue();
        Object bm25 = doc.getMetadata().get("bm25_score");
        if (bm25 instanceof Number n) return n.doubleValue();
        return extractVectorScore(doc);
    }
}
