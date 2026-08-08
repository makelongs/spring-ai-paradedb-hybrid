package com.example.controller;

import com.example.ai.search.SearchMode;
import com.example.ai.service.ChatService;
import com.example.ai.util.DocumentScoreExtractor;
import com.example.domain.dto.ChatStreamResult;
import com.example.domain.dto.SearchHitDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final ObjectMapper objectMapper;

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE + ";charset=UTF-8")
    public Flux<ServerSentEvent<String>> stream(@RequestParam("question") String question,
                                                @RequestParam(value = "mode", defaultValue = "HYBRID") SearchMode mode) {
        ChatStreamResult result = chatService.call(question, mode);

        Flux<ServerSentEvent<String>> docsEvent = Flux.empty();
        if (!result.getDocuments().isEmpty()) {
            String docsJson = serializeDocs(result.getDocuments());
            docsEvent = Flux.just(ServerSentEvent.builder(docsJson).event("documents").build());
        }

        Flux<ServerSentEvent<String>> contentEvents = result.getContent()
                .map(text -> ServerSentEvent.builder(text).event("content").build());

        return Flux.concat(docsEvent, contentEvents);
    }

    private String serializeDocs(List<Document> docs) {
        try {
            List<SearchHitDTO> hits = new ArrayList<>();
            for (int i = 0; i < docs.size(); i++) {
                Document d = docs.get(i);
                hits.add(SearchHitDTO.builder()
                        .id(d.getId())
                        .content(d.getText())
                        .score(DocumentScoreExtractor.extractScore(d))
                        .source("retrieval")
                        .rank(i + 1)
                        .build());
            }
            return objectMapper.writeValueAsString(Map.of("documents", hits));
        } catch (Exception e) {
            log.error("serialize docs failed", e);
            return "{\"documents\":[]}";
        }
    }
}
