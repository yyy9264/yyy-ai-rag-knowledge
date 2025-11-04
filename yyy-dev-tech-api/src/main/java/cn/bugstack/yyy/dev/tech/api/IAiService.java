package cn.bugstack.yyy.dev.tech.api;

import org.springframework.ai.chat.ChatResponse;
import reactor.core.publisher.Flux;

public interface IAiService {

    ChatResponse chat(String model,String message);

    Flux<ChatResponse> chatStream(String model,String message);

    Flux<ChatResponse> chatStreamRag(String model,String ragtag,String message);
}
