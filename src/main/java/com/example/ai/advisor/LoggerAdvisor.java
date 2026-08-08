package com.example.ai.advisor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class LoggerAdvisor extends AbstractStreamAdvisor {

    @Override
    public String getName() {
        return "MyLoggerAdvisor";
    }

    @Override
    public int getOrder() {
        return -150;
    }

    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
        String userText = "";
        if (request.prompt() != null && request.prompt().getUserMessage() != null) {
            userText = request.prompt().getUserMessage().getText();
        }
        String preview = userText.length() > 80 ? userText.substring(0, 80) + "..." : userText;
        log.info("prompt | phase=user | preview={}", preview);
        return request;
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        if (response.chatResponse() != null
                && response.chatResponse().getResult() != null
                && response.chatResponse().getResult().getOutput() != null) {
            String text = response.chatResponse().getResult().getOutput().getText();
            String preview = text == null ? "(empty)" : (text.length() > 80 ? text.substring(0, 80) + "..." : text);
            log.info("response | phase=done | preview={}", preview);
        } else {
            log.info("response | phase=done | preview=(empty)");
        }
        return response;
    }
}
