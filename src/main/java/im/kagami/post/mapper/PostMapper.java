package im.kagami.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import im.kagami.post.domain.Post;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PostMapper extends BaseMapper<Post> {

    /**
     * Pinned-first, newest-first published posts with optional tag join in XML; {@link Page} must
     * stay first so {@code PaginationInnerInterceptor} applies paging.
     */
    Page<Post> selectPublishedPage(Page<Post> page, @Param("tagName") String tagName);
}
