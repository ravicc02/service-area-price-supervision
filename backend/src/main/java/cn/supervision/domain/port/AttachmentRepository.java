package cn.supervision.domain.port;

import cn.supervision.domain.model.Attachment;
import java.util.List;
import java.util.Optional;

public interface AttachmentRepository {
    Optional<Attachment> byId(long id);
    boolean exists(long id);
    long insert(String fileName, String fileType, long fileSize, String storedPath,
                long uploadedBy, Long storeId, Long regionId);
    void link(List<Long> ids, Long storeId, Long regionId);
}
