package com.example.ai.search;

import com.example.ai.config.HybridSearchProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Slf4j
@Service
@RequiredArgsConstructor
public class HybridSearchService {

    private final RetrievalService retrievalService;
    private final HybridSearchProperties props;

    @Qualifier("hybridSearchExecutor")
    private final Executor hybridSearchExecutor;

    public List<Document> search(String query) {
        if (query == null || query.isBlank()) {
            return Collections.emptyList();
        }

        log.info("hybrid search query={} | mode={} | vecWeight={} | bm25Weight={}",
                query, props.getFusionMode(), props.getVectorWeight(), props.getBm25Weight());

        CompletableFuture<List<Document>> vecFuture =
                CompletableFuture.supplyAsync(() -> retrievalService.vectorSearch(query), hybridSearchExecutor)
                        .exceptionally(ex -> {
                            log.warn("vector search degraded: {}", ex.getMessage());
                            return List.of();
                        });

        CompletableFuture<List<Document>> bm25Future =
                CompletableFuture.supplyAsync(() -> retrievalService.bm25Search(query), hybridSearchExecutor)
                        .exceptionally(ex -> {
                            log.warn("bm25 search degraded: {}", ex.getMessage());
                            return List.of();
                        });

        CompletableFuture.allOf(vecFuture, bm25Future).join();
        List<Document> vecDocs = vecFuture.join();
        List<Document> bm25Docs = bm25Future.join();

        log.info("vector search done | hits={}", vecDocs.size());
        log.info("bm25 search done | hits={}", bm25Docs.size());

        List<Document> fused = switch (props.getFusionMode()) {
            case WEIGHTED_RRF -> weightedRrfFuse(vecDocs, bm25Docs);
            case SCORE_FUSION -> scoreFusion(vecDocs, bm25Docs);
        };

        log.info("fused done | mode={} | topK={}", props.getFusionMode(), fused.size());
        return fused;
    }

    private List<Document> weightedRrfFuse(List<Document> vecDocs, List<Document> bm25Docs) {
        int k = props.getRrfK();
        double wVec = props.getVectorWeight();
        double wBm25 = props.getBm25Weight();

        Map<String, Double> scoreMap = new LinkedHashMap<>();
        Map<String, Document> docMap = new LinkedHashMap<>();

        for (int rank = 0; rank < vecDocs.size(); rank++) {
            accumulateWeighted(scoreMap, docMap, vecDocs.get(rank), wVec, k, rank);
        }
        for (int rank = 0; rank < bm25Docs.size(); rank++) {
            accumulateWeighted(scoreMap, docMap, bm25Docs.get(rank), wBm25, k, rank);
        }

        return sortAndBuild(scoreMap, docMap, "rrf_score");
    }

    private List<Document> scoreFusion(List<Document> vecDocs, List<Document> bm25Docs) {
        double wVec = props.getVectorWeight();
        double wBm25 = props.getBm25Weight();

        Map<String, Double> scoreMap = new LinkedHashMap<>();
        Map<String, Document> docMap = new LinkedHashMap<>();

        if (!vecDocs.isEmpty()) {
            List<Double> rawVecScores = vecDocs.stream()
                    .map(com.example.ai.util.DocumentScoreExtractor::extractVectorScore)
                    .toList();
            double vecMin = rawVecScores.stream().min(Double::compare).orElse(0.0);
            double vecMax = rawVecScores.stream().max(Double::compare).orElse(1.0);
            double vecRange = vecMax - vecMin;

            for (int i = 0; i < vecDocs.size(); i++) {
                double normalized = vecRange > 0.0001
                        ? (rawVecScores.get(i) - vecMin) / vecRange
                        : 1.0;
                accumulateScore(scoreMap, docMap, vecDocs.get(i), wVec * normalized);
            }
        }

        if (!bm25Docs.isEmpty()) {
            List<Double> rawBm25Scores = bm25Docs.stream()
                    .map(com.example.ai.util.DocumentScoreExtractor::extractBm25Score)
                    .toList();
            double bm25Min = rawBm25Scores.stream().min(Double::compare).orElse(0.0);
            double bm25Max = rawBm25Scores.stream().max(Double::compare).orElse(1.0);
            double bm25Range = bm25Max - bm25Min;

            for (int i = 0; i < bm25Docs.size(); i++) {
                double normalized = bm25Range > 0.0001
                        ? (rawBm25Scores.get(i) - bm25Min) / bm25Range
                        : 1.0;
                accumulateScore(scoreMap, docMap, bm25Docs.get(i), wBm25 * normalized);
            }
        }

        return sortAndBuild(scoreMap, docMap, "fusion_score");
    }

    private void accumulateWeighted(Map<String, Double> scoreMap,
                                    Map<String, Document> docMap,
                                    Document doc, double weight, int k, int rank) {
        String key = deduplicationKey(doc);
        scoreMap.merge(key, weight * (1.0 / (k + rank + 1)), Double::sum);
        docMap.putIfAbsent(key, doc);
    }

    private void accumulateScore(Map<String, Double> scoreMap,
                                 Map<String, Document> docMap,
                                 Document doc, double weightedScore) {
        String key = deduplicationKey(doc);
        scoreMap.merge(key, weightedScore, Double::sum);
        docMap.putIfAbsent(key, doc);
    }

    private List<Document> sortAndBuild(Map<String, Double> scoreMap,
                                        Map<String, Document> docMap,
                                        String scoreKey) {
        return scoreMap.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(props.getFinalTopK())
                .map(e -> {
                    Document doc = docMap.get(e.getKey());
                    Map<String, Object> meta = new HashMap<>(doc.getMetadata());
                    meta.put(scoreKey, e.getValue());
                    return Document.builder()
                            .id(doc.getId())
                            .text(doc.getText())
                            .metadata(meta)
                            .build();
                })
                .toList();
    }

    private String deduplicationKey(Document doc) {
        return (doc.getId() != null && !doc.getId().isBlank())
                ? doc.getId()
                : "hash_" + doc.getText().hashCode();
    }
}
