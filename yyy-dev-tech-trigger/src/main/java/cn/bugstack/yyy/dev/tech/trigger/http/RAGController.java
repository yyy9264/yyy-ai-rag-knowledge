package cn.bugstack.yyy.dev.tech.trigger.http;

import cn.bugstack.yyy.dev.tech.api.IRAGService;
import cn.bugstack.yyy.dev.tech.api.response.Response;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RList;
import org.redisson.api.RedissonClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.ollama.OllamaChatClient;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.PgVectorStore;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@RestController()
@CrossOrigin("*")
@RequestMapping("/api/v1/rag/")
public class RAGController implements IRAGService {
    @Resource
    private OllamaChatClient ollamaChatClient;
    @Resource
    private TokenTextSplitter tokenTextSplitter;
    @Resource
    private PgVectorStore pgVectorStore;
    @Resource
    private RedissonClient redissonClient;

    @RequestMapping(value = "query_rag_tag_list", method = RequestMethod.GET)
    @Override
    public Response<List<String>> queryRagTagList() {
        RList<String> elements = redissonClient.getList("ragTag");
        return Response.<List<String>>builder()
                        .code("0000")
                        .info("知识库查询完成")
                        .data(elements)
                        .build();
    }

    @RequestMapping(value = "upload_file", method = RequestMethod.POST,headers = "Content-Type=multipart/form-data")
    @Override
    public Response<String> uploadFile(@RequestParam("ragTag") String ragTag, @RequestParam("file") List<MultipartFile> files) {
        log.info("上传知识库开始");
        //使用TikaDocumentReader读取解析文档
        for (MultipartFile file : files) {
            TikaDocumentReader reader = new TikaDocumentReader(file.getResource());
            //使用TokenTextSplitter对文档进行分块处理
             List<Document> documents = reader.get();
             List<Document> documentSplitterList = tokenTextSplitter.apply(documents);
             //添加元数据标记
             documents.forEach(document -> document.getMetadata().put("knowledge", ragTag));
             documentSplitterList.forEach(document -> document.getMetadata().put("knowledge", ragTag));
             //存储到数据向量库
             pgVectorStore.add(documentSplitterList);
        }
        //判断当前知识库tag在redis中是否存在
        RList<String> elements = redissonClient.getList("ragTag");
        if(!elements.contains(ragTag)) {
            elements.add(ragTag);
        }
        return Response.<String>builder()
                        .code("0000")
                        .info("知识库上传完成")
                        .build();
    }
}
