package com.example.ai.config;

import com.alibaba.cloud.ai.transformer.splitter.SentenceSplitter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SplitterConfig {

    @Bean
    public SentenceSplitter sentenceSplitter() {
        return new SentenceSplitter();
    }
}
