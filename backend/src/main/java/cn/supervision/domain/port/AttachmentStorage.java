package cn.supervision.domain.port;

public interface AttachmentStorage {
    /** 保存附件字节，返回存储路径标识。 */
    String store(byte[] content, String extension);
    byte[] read(String storedPath);
    boolean exists(String storedPath);
}
