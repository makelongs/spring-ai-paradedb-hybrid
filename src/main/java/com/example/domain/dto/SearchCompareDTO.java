package com.example.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchCompareDTO {

    private String query;
    private SearchResultDTO vector;
    private SearchResultDTO bm25;
    private SearchResultDTO hybrid;
}
