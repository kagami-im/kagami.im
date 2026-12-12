package im.kagami.user.dto;

import im.kagami.user.domain.User;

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
