package com.example.ai.advisor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS;

/**
 * 检索增强型 Advisor 抽象基类。
 * 封装统一的提示词模板、before/after 流程与 context 复用机制，
 * 子类只需实现 {@link #retrieve(String)} 提供具体的检索方式。
 */
@Slf4j
public abstract class AbstractQuestionAnswerAdvisor implements BaseAdvisor {

    protected static final PromptTemplate DEFAULT_PROMPT_TEMPLATE = new PromptTemplate("""
            {query}

            Context information is below, surrounded by ---------------------

            ---------------------
            {question_answer_context}
            ---------------------

            Given the context and provided history information and not prior knowledge,
            reply to the user comment. If the answer is not in the context, inform
            the user that you can't answer the question.
            """);

    private final PromptTemplate promptTemplate;
    private final int order;

    protected AbstractQuestionAnswerAdvisor(PromptTemplate promptTemplate, int order) {
        this.promptTemplate = promptTemplate != null ? promptTemplate : DEFAULT_PROMPT_TEMPLATE;
        this.order = order;
    }

    protected abstract List<Document> retrieve(String query);

    @Override
    public final int getOrder() {
        return order;
    }

    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain advisorChain) {
        String query = request.prompt().getUserMessage().getText();
        if (query == null || query.isBlank()) {
            log.warn("advisor | name={} | action=skip | reason=empty-query", getName());
            return request;
        }

        log.info("advisor | name={} | query={}", getName(), query);

        @SuppressWarnings("unchecked")
        List<Document> documents = (List<Document>) request.context().get(RETRIEVED_DOCUMENTS);
        if (documents == null) {
            documents = retrieve(query);
            if (documents.isEmpty()) {
                log.warn("retrieval | hits=0 | query={}", query);
            } else {
                log.info("retrieval | hits={} | query={}", documents.size(), query);
            }
        } else {
            log.info("retrieval | reused={} | from=context | query={}", documents.size(), query);
        }

        Map<String, Object> context = new HashMap<>(request.context());
        context.put(RETRIEVED_DOCUMENTS, documents);

        String documentContext = documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining(System.lineSeparator()));

        String renderedPrompt = promptTemplate.render(Map.of(
                "query", query,
                "question_answer_context", documentContext
        ));

        log.info("prompt augmented | length={}", renderedPrompt.length());

        return request.mutate()
                .prompt(request.prompt().augmentUserMessage(renderedPrompt))
                .context(context)
                .build();
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain advisorChain) {
        ChatResponse.Builder chatResponseBuilder = response.chatResponse() != null
                ? ChatResponse.builder().from(response.chatResponse())
                : ChatResponse.builder();

        chatResponseBuilder.metadata(RETRIEVED_DOCUMENTS,
                response.context().get(RETRIEVED_DOCUMENTS));

        return ChatClientResponse.builder()
                .chatResponse(chatResponseBuilder.build())
                .context(response.context())
                .build();
    }
}
