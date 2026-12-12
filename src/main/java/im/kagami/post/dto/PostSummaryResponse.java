package im.kagami.post.dto;

import im.kagami.post.domain.Post;
import im.kagami.post.domain.Tag;
import im.kagami.user.dto.AuthorSummaryResponse;

import java.time.OffsetDateTime;
import java.util.List;

public record PostSummaryResponse(
        Long id,
        String slug,
        String title,
        String summary,
        String coverUrl,
        Boolean pinned,
        Integer readingMinutes,
        OffsetDateTime publishedAt,
        AuthorSummaryResponse author,
        List<PostTagResponse> tags
) {

    public static PostSummaryResponse from(Post post, AuthorSummaryResponse author, List<Tag> tags) {
        return new PostSummaryResponse(
                post.getId(),
                post.getSlug(),
                post.getTitle(),
                post.getSummary(),
                post.getCoverUrl(),
                post.getPinned(),
                post.getReadingMinutes(),
                post.getPublishedAt(),
                author,
                tags.stream().map(PostTagResponse::from).toList());
    }
}
