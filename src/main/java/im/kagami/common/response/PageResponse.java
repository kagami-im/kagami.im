package im.kagami.common.response;

import java.util.List;

/**
 * Framework-neutral pagination envelope so the common layer does not leak MyBatis-Plus {@code IPage}.
 */
public record PageResponse<T>(List<T> items, long total, long page, long size) {

    public static <T> PageResponse<T> of(long page, long size, long total, List<T> items) {
        return new PageResponse<>(items, total, page, size);
    }
}
