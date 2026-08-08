package com.example.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.ai.document.Document;
import reactor.core.publisher.Flux;

import java.util.List;

@Data
@AllArgsConstructor
public class ChatStreamResult {
    private List<Document> documents;
    private Flux<String> content;
}
