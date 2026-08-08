package com.example.ai.init;

import com.example.mapper.VectorStoreMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Slf4j
@Order(1)
@Component
@RequiredArgsConstructor
public class DocumentInitRunner implements ApplicationRunner {


    private final DocumentLoader documentLoader;
    private final VectorStoreMapper vectorStoreMapper;

    @Override
    public void run(ApplicationArguments args) {
        long count = vectorStoreMapper.selectCount();
        if (count > 0L) {
            log.info("vector store already has {} documents, skip initialization", count);
            return;
        }

        log.info("vector store is empty, start loading default document...");
        documentLoader.loadDocumentToRAG();
        log.info("document initialization completed");
    }
}
