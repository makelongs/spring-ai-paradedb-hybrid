package com.example.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FtsHit {
    private String id;
    private String content;
    private String metadata;
    private Double bm25Score;
}
