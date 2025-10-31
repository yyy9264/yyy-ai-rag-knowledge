package cn.bugstack.yyy.dev.tech.api;

import cn.bugstack.yyy.dev.tech.api.response.Response;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface IRAGService {
    //查询知识库标记
     Response<List<String>> queryRagTagList();

    //批量上传知识
     Response<String> uploadFile(String ragTag, List<MultipartFile> files); //MultipartFile是Spring框架中专门用于处理HTTP multipart/form-data请求的接口，主要用于文件上传功能

    //拉取远程git仓库便利仓库文件并上传到知识库
     Response<String> pullRepoAndUpload(String repoUrl, String username, String password) throws Exception;
}
