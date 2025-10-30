package cn.bugstack.yyy.dev.tech.test;

import com.alibaba.fastjson.JSON;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.ai.chat.ChatResponse;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.ollama.OllamaChatClient;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.PgVectorStore;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@SpringBootTest
@Slf4j
@RunWith(SpringRunner.class) //告诉 JUnit 使用 Spring 提供的测试运行器来执行测试用例。
public class RAGTest {
    @Resource
    private OllamaChatClient ollamaChatClient;
    @Resource
    private TokenTextSplitter tokenTextSplitter;
    @Resource
    private PgVectorStore pgVectorStore;
    @Resource
    private SimpleVectorStore simpleVectorStore;

    //测试上传知识库
    @Test
    public void upload(){
        //使用TikaDocumentReader读取解析文档
        TikaDocumentReader reader = new TikaDocumentReader("./data/file.text");
        //使用TokenTextSplitter对文档进行分块处理
        List<Document> documents = reader.get();
        List<Document> documentSplitterList = tokenTextSplitter.apply(documents);

        //添加元数据标记
        documents.forEach(document -> document.getMetadata().put("knowledge", "知识库名称"));
        documentSplitterList.forEach(document -> document.getMetadata().put("knowledge", "知识库名称"));
        //存储到数据向量库
        pgVectorStore.add(documentSplitterList);

        log.info("知识库上传完成");
    }

    //测试聊天
    @Test
    public void chat(){
        //提问信息
        String message = "王大瓜哪年出生";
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
        ChatResponse chatResponse = ollamaChatClient.call(new Prompt(messages, OllamaOptions.create().withModel("deepseek-r1:1.5b")));
        log.info("大模型回答：{}", JSON.toJSONString(chatResponse));
    }
}
