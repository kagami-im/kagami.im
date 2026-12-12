package im.kagami.security.dto;

/** {@code expiresIn} is in seconds (mirrors {@code jwt.expiration-in}). */
public record LoginResponse(String accessToken, long expiresIn) {
}
