package com.example.ai.search;

import com.example.ai.config.HybridSearchProperties;
import com.example.domain.dto.FtsHit;
import com.example.mapper.VectorStoreMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class RetrievalService {

    private final VectorStore vectorStore;
    private final VectorStoreMapper vectorStoreMapper;
    private final HybridSearchProperties props;

    public List<Document> vectorSearch(String query) {
        SearchRequest req = SearchRequest.builder()
                .query(query)
                .topK(props.getVectorTopK())
                .similarityThreshold(props.getSimilarityThreshold())
                .build();
        List<Document> results = vectorStore.similaritySearch(req);
        return results == null ? List.of() : results;
    }

    public List<Document> bm25Search(String query) {
        String safeQuery = sanitize(query);
        List<FtsHit> hits = vectorStoreMapper.searchByBm25(safeQuery, props.getBm25TopK());
        return hits.stream().map(hit -> {
            Map<String, Object> meta = new HashMap<>();
            meta.put("source", "bm25");
            meta.put("bm25_score", hit.getBm25Score());
            meta.put("doc_id", hit.getId());
            return new Document(hit.getId(), hit.getContent(), meta);
        }).toList();
    }

    private String sanitize(String input) {
        return input.replaceAll("[\\\\'\";()&|!<>*@]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
