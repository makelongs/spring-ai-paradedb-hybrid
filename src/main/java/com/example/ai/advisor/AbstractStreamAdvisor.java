package com.example.ai.advisor;

import org.springframework.ai.chat.client.ChatClientMessageAggregator;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import reactor.core.publisher.Flux;


public abstract class AbstractStreamAdvisor implements BaseAdvisor {

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        ChatClientRequest newRequest = before(request, chain);
        Flux<ChatClientResponse> responseFlux = chain.nextStream(newRequest);
        return new ChatClientMessageAggregator()
                .aggregateChatClientResponse(responseFlux, aggregated -> after(aggregated, chain));
    }
}
