package com.example.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "hybrid-search")
public class HybridSearchProperties {

    private int vectorTopK = 10;
    private int bm25TopK = 10;
    private int finalTopK = 10;
    private double similarityThreshold = 0.5;
    private double vectorWeight = 0.5;
    private double bm25Weight = 0.5;
    private int rrfK = 60;
    private int order = -100;
    private FusionMode fusionMode = FusionMode.WEIGHTED_RRF;

    public enum FusionMode {
        WEIGHTED_RRF,
        SCORE_FUSION
    }
}
