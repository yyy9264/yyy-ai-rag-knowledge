package cn.bugstack.yyy.dev.tech.test;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.PgVectorStore;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;

@SpringBootTest
@Slf4j
@RunWith(SpringRunner.class)
public class JGitTest {
    @Resource
    private TokenTextSplitter tokenTextSplitter;
    @Resource
    private PgVectorStore pgVectorStore;
    //使用JGit库克隆远程仓库到本地
    @Test
    public void test() throws GitAPIException {
        String repoUrl = "https://github.com/yyy9264/group-buy-market.git";
        String username = "yyy9264";
        String password = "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";

        String localPath = "./cloned-repo";
        log.info("克隆路径：" + new File(localPath).getAbsolutePath());

        //先将路径下的文件清空
        FileUtils.deleteQuietly(new File(localPath));

        //拉取远程仓库
        Git git = Git.cloneRepository()
                .setURI(repoUrl)
                .setDirectory(new File(localPath))
                .setCredentialsProvider(new UsernamePasswordCredentialsProvider(username, password))
                .call();

        git.close();
    }

    //遍历仓库文件并上传到知识库
    @Test
    public void test_file() throws GitAPIException, IOException {
        //遍历克隆仓库目录下的所有文件
        //Files.walkFileTree 是一个Java NIO工具，用于递归地遍历目录下的所有文件和子目录。
        //Paths.get("./cloned-repo") 指定了遍历的起始目录。
        //new SimpleFileVisitor<>() 是一个文件访问器，我们需要重写它的方法来定义在访问文件时执行的操作。
        //visitFile 方法会在遍历到每个文件时被调用。
        Files.walkFileTree(Paths.get("./cloned-repo"),new SimpleFileVisitor<>(){
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                //记录文件路径
                log.info("文件路劲：{}", file.toString());

                //读取文件内容
                // 将文件路径（Path）包装成Spring的Resource对象，以便后续处理。
//                PathResource resource = new PathResource(file);
//                //使用TikaDocumentReader解析文件
//                TikaDocumentReader reader = new TikaDocumentReader(resource);
//                List<Document> documents = reader.get();
//
//                //使用TokenTestSplitter将文件分块
//                List<Document> documentList = tokenTextSplitter.apply(documents);
//
//                //将数据打标签
//                documents.forEach(document -> document.getMetadata().put("knowledge","group-buy-market"));
//                documentList.forEach(document -> document.getMetadata().put("knowledge","group-buy-market"));
//                //将元数据存储到向量库
//                pgVectorStore.accept(documentList);
                // 7. 继续遍历
                // 返回 FileVisitResult.CONTINUE 表示继续遍历下一个文件。
                return FileVisitResult.CONTINUE;
            }
        });




    }
}
