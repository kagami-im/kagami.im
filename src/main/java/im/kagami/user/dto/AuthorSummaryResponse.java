package im.kagami.user.dto;

import im.kagami.user.domain.User;

/**
 * Compact public author summary shared by posts and comments. Deliberately narrow: no email, no
 * bio, nothing the reader does not need.
 */
public record AuthorSummaryResponse(
        Long id,
        String username,
        String nickname,
        String avatarUrl
) {

    public static AuthorSummaryResponse from(User user) {
        if (user == null) {
            return null;
        }
        return new AuthorSummaryResponse(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getAvatarUrl());
    }
}
