package cn.supervision.domain.model;
import java.time.LocalDateTime;
public record Attachment(long id, String fileName, String fileType, long fileSize, String storedPath,
                         Long uploadedBy, Long storeId, Long regionId, LocalDateTime createdAt) {}
