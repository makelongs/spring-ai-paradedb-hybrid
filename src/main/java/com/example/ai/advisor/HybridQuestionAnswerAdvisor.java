package com.example.ai.advisor;

import com.example.ai.config.HybridSearchProperties;
import com.example.ai.search.HybridSearchService;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class HybridQuestionAnswerAdvisor extends AbstractQuestionAnswerAdvisor {

    private final HybridSearchService hybridSearchService;

    @Autowired
    public HybridQuestionAnswerAdvisor(HybridSearchService hybridSearchService,
                                       HybridSearchProperties props) {
        super(DEFAULT_PROMPT_TEMPLATE, props.getOrder());
        this.hybridSearchService = hybridSearchService;
    }

    @Override
    protected List<Document> retrieve(String query) {
        return hybridSearchService.search(query);
    }

    @Override
    public String getName() {
        return "HybridQuestionAnswerAdvisor";
    }
}
