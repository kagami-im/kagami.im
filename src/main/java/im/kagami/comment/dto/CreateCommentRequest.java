package im.kagami.comment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code parentId} selects the top-level comment to reply to; {@code null} creates a top-level comment. */
public record CreateCommentRequest(
        @NotBlank @Size(max = 1000) String content,
        Long parentId
) {
}
