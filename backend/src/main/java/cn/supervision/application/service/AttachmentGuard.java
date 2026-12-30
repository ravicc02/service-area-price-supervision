package cn.supervision.application.service;

import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.port.AttachmentRepository;
import java.util.List;
import org.springframework.stereotype.Service;

/** 附件引用校验与归属链接（报送/巡检/参考价/工单共用）。 */
@Service
class AttachmentGuard {
    private final AttachmentRepository attachments;
    AttachmentGuard(AttachmentRepository attachments) { this.attachments = attachments; }

    void validate(List<Long> ids) {
        if (ids.size() > 3) throw BusinessException.bad("附件最多 3 张");
        for (Long id : ids)
            if (!attachments.exists(id)) throw BusinessException.bad("附件不存在: " + id);
    }

    void link(List<Long> ids, Long storeId, Long regionId) {
        attachments.link(ids, storeId, regionId);
    }
}
