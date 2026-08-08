package com.example.ai.init;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.markdown.MarkdownDocumentReader;
import org.springframework.ai.reader.markdown.config.MarkdownDocumentReaderConfig;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentLoader {

    private static final int BATCH_SIZE = 25;

    private final VectorStore vectorStore;
    private final ResourcePatternResolver resourcePatternResolver;

    public void loadDocumentToRAG() {
        log.info("document loading | phase=start");
        Resource[] resources;
        try {
            resources = resourcePatternResolver.getResources("classpath:document/*.md");
        } catch (IOException e) {
            log.error("document loading failed | reason={}", e.getMessage());
            return;
        }

        List<Document> allDocuments = new ArrayList<>();
        for (Resource resource : resources) {
            String fileName = resource.getFilename();
            MarkdownDocumentReaderConfig config = MarkdownDocumentReaderConfig.builder()
                    .withHorizontalRuleCreateDocument(true)
                    .withIncludeCodeBlock(false)
                    .withIncludeBlockquote(false)
                    .withAdditionalMetadata("filename", fileName)
                    .build();
            MarkdownDocumentReader reader = new MarkdownDocumentReader(resource, config);
            allDocuments.addAll(reader.get());
        }

        batchAdd(allDocuments);
        log.info("document loading | phase=done | total={}", allDocuments.size());
    }

    private void batchAdd(List<Document> documents) {
        for (int i = 0; i < documents.size(); i += BATCH_SIZE) {
            int end = Math.min(i + BATCH_SIZE, documents.size());
            vectorStore.add(documents.subList(i, end));
        }
    }
}
