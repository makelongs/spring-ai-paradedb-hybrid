package com.example.ai.advisor;

import com.example.ai.config.HybridSearchProperties;
import com.example.ai.search.RetrievalService;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class Bm25QuestionAnswerAdvisor extends AbstractQuestionAnswerAdvisor {

    private final RetrievalService retrievalService;

    @Autowired
    public Bm25QuestionAnswerAdvisor(RetrievalService retrievalService,
                                     HybridSearchProperties props) {
        super(DEFAULT_PROMPT_TEMPLATE, props.getOrder());
        this.retrievalService = retrievalService;
    }

    @Override
    protected List<Document> retrieve(String query) {
        return retrievalService.bm25Search(query);
    }

    @Override
    public String getName() {
        return "Bm25QuestionAnswerAdvisor";
    }
}
