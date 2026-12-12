package im.kagami.common.response;

/**
 * Uniform API response envelope applied automatically by {@code ResultWrapperAdvice}.
 *
 * @param code 200 on success, otherwise an {@code ErrorCode} value
 */
public record R<T>(int code, String msg, T data) {

    /** Success code, kept in sync with the frontend SUCCESS_CODE constant. */
    public static final int SUCCESS = 200;
    public static final String SUCCESS_MSG = "success";

    public static <T> R<T> success(T data) {
        return new R<>(SUCCESS, SUCCESS_MSG, data);
    }

    public static <T> R<T> success() {
        return success(null);
    }

    /** Failure response; {@code data} may hold a field-name to message map. */
    public static <T> R<T> fail(int code, String msg, T data) {
        return new R<>(code, msg, data);
    }
}
