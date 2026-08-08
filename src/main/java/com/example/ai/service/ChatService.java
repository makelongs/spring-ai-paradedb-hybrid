package com.example.ai.service;

import com.example.ai.advisor.Bm25QuestionAnswerAdvisor;
import com.example.ai.advisor.HybridQuestionAnswerAdvisor;
import com.example.ai.advisor.LoggerAdvisor;
import com.example.ai.advisor.TimingAdvisor;
import com.example.ai.advisor.VectorQuestionAnswerAdvisor;
import com.example.ai.search.HybridSearchService;
import com.example.ai.search.RetrievalService;
import com.example.ai.search.SearchMode;
import com.example.domain.dto.ChatStreamResult;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatModel chatModel;
    private final HybridQuestionAnswerAdvisor hybridAdvisor;
    private final VectorQuestionAnswerAdvisor vectorAdvisor;
    private final Bm25QuestionAnswerAdvisor bm25Advisor;
    private final LoggerAdvisor loggerAdvisor;
    private final TimingAdvisor timingAdvisor;
    private final HybridSearchService hybridSearchService;
    private final RetrievalService retrievalService;

    private ChatClient chatClient;

    @PostConstruct
    void initChatClient() {
        OpenAiChatOptions options = OpenAiChatOptions.builder().temperature(0.4).build();
        this.chatClient = ChatClient.builder(chatModel)
                .defaultOptions(options)
                .build();
    }

    public ChatStreamResult call(String question, SearchMode mode) {
        return switch (mode) {
            case HYBRID -> callWithAdvisor(question, hybridAdvisor, hybridSearchService::search);
            case VECTOR -> callWithAdvisor(question, vectorAdvisor, retrievalService::vectorSearch);
            case BM25  -> callWithAdvisor(question, bm25Advisor, retrievalService::bm25Search);
            case NONE  -> new ChatStreamResult(List.of(), callDirect(question));
        };
    }

    private ChatStreamResult callWithAdvisor(String question,
                                             Advisor qaAdvisor,
                                             Function<String, List<Document>> retriever) {
        List<Document> docs = retriever.apply(question);
        log.info("pre-retrieval | advisor={} | hits={}", qaAdvisor.getName(), docs.size());

        Map<String, Object> ctx = new HashMap<>();
        ctx.put(RETRIEVED_DOCUMENTS, docs);

        List<Advisor> advisors = List.of(timingAdvisor, loggerAdvisor, qaAdvisor);
        Flux<String> content = chatClient.prompt()
                .user(question)
                .advisors(spec -> spec.params(ctx).advisors(advisors))
                .stream()
                .content();

        return new ChatStreamResult(docs, content);
    }

    private Flux<String> callDirect(String question) {
        return chatClient.prompt()
                .user(question)
                .advisors(timingAdvisor, loggerAdvisor)
                .stream()
                .content();
    }
}
