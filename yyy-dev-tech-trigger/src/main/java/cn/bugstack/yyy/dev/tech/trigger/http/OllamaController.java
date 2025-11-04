package cn.bugstack.yyy.dev.tech.trigger.http;

import cn.bugstack.yyy.dev.tech.api.IAiService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.ChatResponse;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.ollama.OllamaChatClient;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.ai.vectorstore.PgVectorStore;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@CrossOrigin("*")
@RequestMapping("/api/v1/ollama/")
public class OllamaController implements IAiService {
    @Resource
    private OllamaChatClient ollamaChatClient;
    @Resource
    private PgVectorStore pgVectorStore;

    /**
     * http://localhost:8090/api/v1/ollama/generate?model=deepseek-r1:1.5b&message=1+1
     */
    @RequestMapping(value = "generate",method = RequestMethod.GET)
    @Override
    public ChatResponse chat(String model, String message) {
        return ollamaChatClient.call(new Prompt(message, OllamaOptions.create().withModel(model)));
    }

    /**
     * http://localhost:8090/api/v1/ollama/generate_stream?model=deepseek-r1:1.5b&message=hi
     */
    @RequestMapping(value = "generate_stream",method = RequestMethod.GET)
    @Override
    public Flux<ChatResponse> chatStream(String model, String message) {
        return ollamaChatClient.stream(new Prompt(message, OllamaOptions.create().withModel(model)));
    }
    /**
     * http://localhost:8090/api/v1/ollama/generate_stream_rag?model=deepseek-r1:1.5b&ragtag=知识库名称&message=你好
     */
    @RequestMapping(value = "generate_stream_rag",method = RequestMethod.GET)
     @Override
    public Flux<ChatResponse> chatStreamRag(String model, String ragtag, String message) {
        //定义提示词模板
        String SYSTEM_PROMPT = """
                Use the information from the DOCUMENTS section to provide accurate answers but act as if you knew this information innately.
                If unsure, simply state that you don't know.
                Another thing you need to note is that your reply must be in Chinese!
                DOCUMENTS:
                    {documents}
                """;

        //构建搜索请求
        SearchRequest searchRequest = SearchRequest.query(message)
                .withTopK(5)
                .withFilterExpression("knowledge == '知识库名称'");

        //执行相似性搜索
        List<Document> documents = pgVectorStore.similaritySearch(searchRequest);
        //拼接搜索到的文档内容
        String documentsContent = documents.stream()
                .map(Document::getContent)
                .collect(Collectors.joining());

        //构建系统消息：将文档内容放进提示词模板
        Message ragMessage = new SystemPromptTemplate(SYSTEM_PROMPT).createMessage(Map.of("documents", documentsContent));

        //构建完整对话消息
        List<Message> messages = new ArrayList<>();
        messages.add(ragMessage); //添加系统消息
        messages.add(new UserMessage(message)); //添加用户消息

        //调用大模型生成回答
        return ollamaChatClient.stream(new Prompt(messages, OllamaOptions.create().withModel(model)));
    }

}
