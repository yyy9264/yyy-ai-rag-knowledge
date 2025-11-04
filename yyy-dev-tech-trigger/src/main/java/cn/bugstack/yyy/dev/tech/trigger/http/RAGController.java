package cn.bugstack.yyy.dev.tech.trigger.http;

import cn.bugstack.yyy.dev.tech.api.IRAGService;
import cn.bugstack.yyy.dev.tech.api.response.Response;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.redisson.api.RList;
import org.redisson.api.RedissonClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.ollama.OllamaChatClient;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.PgVectorStore;
import org.springframework.core.io.PathResource;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;

@Slf4j
@RestController()
@CrossOrigin("*") //允许所有域名访问这个控制器，解决前端跨域访问后端API的问题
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

    @RequestMapping(value = "file/upload", method = RequestMethod.POST,headers = "Content-Type=multipart/form-data")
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
     @RequestMapping(value = "analyze_git_repository", method = RequestMethod.POST)
     @Override
     public Response<String> pullRepoAndUpload(@RequestParam("repoUrl") String repoUrl, @RequestParam("username") String username, @RequestParam("password") String password) throws Exception {
         log.info("拉取知识库开始");
         String localPath = "./cloned-repo";
         String repoName = getRepoName(repoUrl);
         log.info("克隆路径：" + new File(localPath).getAbsolutePath());
         //先将路径下的文件清空
         FileUtils.deleteQuietly(new File(localPath));
         //拉取远程仓库
         Git git = Git.cloneRepository()
                 .setURI(repoUrl)
                 .setDirectory(new File(localPath))
                 .setCredentialsProvider(new UsernamePasswordCredentialsProvider(username, password))
                 .call();
         //遍历克隆仓库目录下的所有文件
         Files.walkFileTree(Paths.get(localPath),new SimpleFileVisitor<>(){
             @Override
             public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                 log.info("文件路径：" + file.toString());

                 PathResource resource = new PathResource(file);

                 TikaDocumentReader reader = new TikaDocumentReader(resource);
                 List<Document> documents = reader.get();
                 List<Document> documentSplitterList = tokenTextSplitter.apply(documents);

                 documents.forEach(document -> document.getMetadata().put("knowledge", repoName));
                 documentSplitterList.forEach(document -> document.getMetadata().put("knowledge", repoName));
                 pgVectorStore.add(documentSplitterList);
                 return FileVisitResult.CONTINUE;
             }
         });
         //清空克隆临时文件夹
         FileUtils.deleteQuietly(new File(localPath));
         //将知识库标签存入Redis
         RList<String> elements = redissonClient.getList("ragTag");
         if(!elements.contains(repoName)) {
             elements.add(repoName);
         }
         //关闭Git连接
         git.close();
         return Response.<String>builder()
                        .code("0000")
                        .info("知识库上传完成")
                        .build();
     }
    //从Git仓库URL中提取仓库名称，例如：https://github.com/your-username/your-repo.git -> your-repo
    private String getRepoName(String repoUrl) {
        String[] parts = repoUrl.split("/");
        String repoName = parts[parts.length - 1];
        return repoName.replace(".git", "");
    }
}
