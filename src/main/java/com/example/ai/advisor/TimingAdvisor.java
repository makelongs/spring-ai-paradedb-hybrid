package com.example.ai.advisor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class TimingAdvisor extends AbstractStreamAdvisor {

    private static final String START_TIME_KEY = "timing_start_nanos";

    @Override
    public String getName() {
        return "TimingAdvisor";
    }

    @Override
    public int getOrder() {
        return -200;
    }

    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
        Map<String, Object> context = new HashMap<>(request.context());
        context.put(START_TIME_KEY, System.nanoTime());
        log.info("timing | phase=request-start");
        return request.mutate().context(context).build();
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        Object startObj = response.context().get(START_TIME_KEY);
        if (startObj instanceof Long startNanos) {
            long costMs = (System.nanoTime() - startNanos) / 1_000_000;

            int totalTokens = 0;
            String preview = "";

            if (response.chatResponse() != null) {
                var metadata = response.chatResponse().getMetadata();
                if (metadata != null && metadata.getUsage() != null
                        && metadata.getUsage().getTotalTokens() != null) {
                    totalTokens = metadata.getUsage().getTotalTokens().intValue();
                }
                if (response.chatResponse().getResult() != null
                        && response.chatResponse().getResult().getOutput() != null) {
                    preview = response.chatResponse().getResult().getOutput().getText();
                    if (preview != null && preview.length() > 60) {
                        preview = preview.substring(0, 60) + "...";
                    }
                }
            }

            log.info("timing | phase=request-done | cost={}ms | tokens={} | preview={}",
                    costMs, totalTokens, preview);
        } else {
            log.warn("timing | phase=done | error=start-time-missing");
        }

        return response;
    }
}
