package cn.supervision.domain.exception;

/** 业务异常：携带 HTTP 状态码，由 api/error 统一转为 {code,message}。 */
public class BusinessException extends RuntimeException {
    private final int status;
    public BusinessException(int status, String message) { super(message); this.status = status; }
    public int status() { return status; }
    public static BusinessException bad(String m) { return new BusinessException(400, m); }
    public static BusinessException unauthorized(String m) { return new BusinessException(401, m); }
    public static BusinessException forbidden(String m) { return new BusinessException(403, m); }
    public static BusinessException notFound(String m) { return new BusinessException(404, m); }
    public static BusinessException conflict(String m) { return new BusinessException(409, m); }
    public static BusinessException unprocessable(String m) { return new BusinessException(422, m); }
}
