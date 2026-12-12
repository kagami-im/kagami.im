package im.kagami.user.dto;

import im.kagami.user.domain.User;

public record UserMeResponse(
        Long id,
        String username,
        String nickname,
        String avatarUrl
) {

    public static UserMeResponse from(User user) {
        return new UserMeResponse(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getAvatarUrl());
    }
}
