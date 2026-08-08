package com.example.ai.advisor;

import com.example.ai.config.HybridSearchProperties;
import com.example.ai.search.RetrievalService;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class VectorQuestionAnswerAdvisor extends AbstractQuestionAnswerAdvisor {

    private final RetrievalService retrievalService;

    @Autowired
    public VectorQuestionAnswerAdvisor(RetrievalService retrievalService,
                                       HybridSearchProperties props) {
        super(DEFAULT_PROMPT_TEMPLATE, props.getOrder());
        this.retrievalService = retrievalService;
    }

    @Override
    protected List<Document> retrieve(String query) {
        return retrievalService.vectorSearch(query);
    }

    @Override
    public String getName() {
        return "VectorQuestionAnswerAdvisor";
    }
}
