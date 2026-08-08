package com.example.controller;

import com.example.ai.search.SearchCompareService;
import com.example.domain.dto.SearchCompareDTO;
import com.example.domain.dto.SearchResultDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/search")
@RequiredArgsConstructor
public class SearchController {

    private final SearchCompareService searchCompareService;

    @GetMapping("/vector")
    public SearchResultDTO vector(@RequestParam("q") String query) {
        return searchCompareService.searchVector(query);
    }

    @GetMapping("/bm25")
    public SearchResultDTO bm25(@RequestParam("q") String query) {
        return searchCompareService.searchBm25(query);
    }

    @GetMapping("/hybrid")
    public SearchResultDTO hybrid(@RequestParam("q") String query) {
        return searchCompareService.searchHybrid(query);
    }

    @GetMapping("/compare")
    public SearchCompareDTO compare(@RequestParam("q") String query) {
        return searchCompareService.compare(query);
    }
}
