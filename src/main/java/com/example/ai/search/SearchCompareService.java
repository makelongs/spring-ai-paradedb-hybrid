package com.example.ai.search;

import com.example.domain.dto.SearchCompareDTO;
import com.example.domain.dto.SearchHitDTO;
import com.example.domain.dto.SearchResultDTO;
import com.example.ai.util.DocumentScoreExtractor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.ToDoubleFunction;


@Slf4j
@Service
@RequiredArgsConstructor
public class SearchCompareService {

    private final RetrievalService retrievalService;
    private final HybridSearchService hybridSearchService;

    @Qualifier("compareExecutor")
    private final Executor compareExecutor;

    public SearchResultDTO searchVector(String query) {
        long start = System.nanoTime();
        List<Document> docs = retrievalService.vectorSearch(query);
        long costMs = (System.nanoTime() - start) / 1_000_000;

        return buildResult(query, "vector", docs, costMs, DocumentScoreExtractor::extractVectorScore);
    }

    public SearchResultDTO searchBm25(String query) {
        long start = System.nanoTime();
        List<Document> docs = retrievalService.bm25Search(query);
        long costMs = (System.nanoTime() - start) / 1_000_000;

        return buildResult(query, "bm25", docs, costMs, DocumentScoreExtractor::extractBm25Score);
    }

    public SearchResultDTO searchHybrid(String query) {
        long start = System.nanoTime();
        List<Document> docs = hybridSearchService.search(query);
        long costMs = (System.nanoTime() - start) / 1_000_000;

        return buildResult(query, "hybrid", docs, costMs, DocumentScoreExtractor::extractFusionScore);
    }


    public SearchCompareDTO compare(String query) {
        CompletableFuture<SearchResultDTO> vecFuture =
                CompletableFuture.supplyAsync(() -> searchVector(query), compareExecutor)
                        .exceptionally(ex -> fallback(query, "vector", ex));

        CompletableFuture<SearchResultDTO> bm25Future =
                CompletableFuture.supplyAsync(() -> searchBm25(query), compareExecutor)
                        .exceptionally(ex -> fallback(query, "bm25", ex));

        CompletableFuture<SearchResultDTO> hybridFuture =
                CompletableFuture.supplyAsync(() -> searchHybrid(query), compareExecutor)
                        .exceptionally(ex -> fallback(query, "hybrid", ex));

        CompletableFuture.allOf(vecFuture, bm25Future, hybridFuture).join();

        return SearchCompareDTO.builder()
                .query(query)
                .vector(vecFuture.join())
                .bm25(bm25Future.join())
                .hybrid(hybridFuture.join())
                .build();
    }


    private SearchResultDTO buildResult(String query, String mode,
                                        List<Document> docs, long costMs,
                                        ToDoubleFunction<Document> extractor) {
        List<SearchHitDTO> hits = new ArrayList<>();
        for (int i = 0; i < docs.size(); i++) {
            Document d = docs.get(i);
            hits.add(SearchHitDTO.builder()
                    .id(d.getId())
                    .content(d.getText())
                    .score(extractor.applyAsDouble(d))
                    .source(mode)
                    .rank(i + 1)
                    .build());
        }

        log.info("{} search | query={} | hits={} | cost={}ms", mode, query, hits.size(), costMs);

        return SearchResultDTO.builder()
                .query(query)
                .mode(mode)
                .costMs(costMs)
                .total(hits.size())
                .results(hits)
                .build();
    }

    private SearchResultDTO fallback(String query, String mode, Throwable ex) {
        log.warn("{} compare degraded: {}", mode, ex.getMessage());
        return SearchResultDTO.builder()
                .query(query)
                .mode(mode)
                .costMs(0)
                .total(0)
                .results(List.of())
                .build();
    }
}
