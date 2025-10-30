package cn.bugstack.yyy.dev.tech.config;


import org.springframework.ai.ollama.OllamaChatClient;
import org.springframework.ai.ollama.OllamaEmbeddingClient;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.PgVectorStore;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class OllamaConfig {

    @Bean
    public OllamaApi ollamaApi(@Value("${spring.ai.ollama.base-url}") String baseUrl){
        return new OllamaApi(baseUrl);
    }

    @Bean
    public OllamaChatClient ollamaChatClient(OllamaApi ollamaApi){
        return new OllamaChatClient(ollamaApi);
    }

    //用于文本切割的工具
    @Bean
    public TokenTextSplitter tokenTextSplitter(){
        return new TokenTextSplitter();
    }

    @Bean
    //本地存储
    public SimpleVectorStore simpleVectorStore(OllamaApi ollamaApi){
        //使用Ollama api创建嵌入客户端，负责将文本转换为向量
        OllamaEmbeddingClient embeddingClient = new OllamaEmbeddingClient(ollamaApi);
        //模型配置：使用"nomic-embed-text"模型，这是一个专门用于文本嵌入的模型
        embeddingClient.withDefaultOptions(OllamaOptions.create().withModel("nomic-embed-text"));
        //向量存储器的创建
        return new SimpleVectorStore(embeddingClient);
    }

    @Bean
    //向量存储
    public PgVectorStore pgVectorStore(OllamaApi ollamaApi, JdbcTemplate jdbcTemplate){
        OllamaEmbeddingClient embeddingClient = new OllamaEmbeddingClient(ollamaApi);
        embeddingClient.withDefaultOptions(OllamaOptions.create().withModel("nomic-embed-text"));
        return new PgVectorStore(jdbcTemplate,embeddingClient);
    }
}
