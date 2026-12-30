package cn.supervision.application.service;

import cn.supervision.application.command.UploadCommand;
import cn.supervision.application.dto.AttachmentDownload;
import cn.supervision.application.dto.AttachmentView;
import cn.supervision.application.port.in.AttachmentUseCase;
import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.Account;
import cn.supervision.domain.model.Attachment;
import cn.supervision.domain.port.AttachmentRepository;
import cn.supervision.domain.port.AttachmentStorage;
import cn.supervision.domain.port.OrgRepository;
import java.util.Locale;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 附件上传（JPG/PNG、5MB）与按范围下载。 */
@Service
public class AttachmentService implements AttachmentUseCase {
    private final AttachmentRepository attachments;
    private final AttachmentStorage storage;
    private final OrgRepository org;
    private final ScopeService scope;

    public AttachmentService(AttachmentRepository attachments, AttachmentStorage storage,
                             OrgRepository org, ScopeService scope) {
        this.attachments = attachments;
        this.storage = storage;
        this.org = org;
        this.scope = scope;
    }

    @Override
    @Transactional
    public AttachmentView upload(long actorId, UploadCommand command) {
        Account u = scope.actor(actorId);
        byte[] content = command.content();
        if (content == null || content.length == 0) throw BusinessException.bad("文件不能为空");
        if (content.length > 5L * 1024 * 1024) throw BusinessException.bad("附件不能超过 5MB");
        String name = command.fileName() == null ? "file" : command.fileName();
        String lower = name.toLowerCase(Locale.ROOT);
        String ext = lower.endsWith(".jpg") || lower.endsWith(".jpeg") ? "jpg"
            : lower.endsWith(".png") ? "png" : null;
        String ct = command.contentType();
        boolean ctOk = "image/jpeg".equals(ct) || "image/png".equals(ct);
        if (ext == null || !ctOk) throw BusinessException.bad("仅支持 JPG/PNG 图片");
        if (("jpg".equals(ext) && !"image/jpeg".equals(ct))
            || ("png".equals(ext) && !"image/png".equals(ct)))
            throw BusinessException.bad("文件扩展名与类型不一致");
        String storedPath = storage.store(content, ext);
        Long storeId = u.isStore() ? u.storeId() : null;
        Long regionId = u.isRegulator() ? u.regionId()
            : (storeId != null ? org.regionOfStore(storeId) : null);
        long id = attachments.insert(name, ct, content.length, storedPath, u.id(), storeId, regionId);
        return new AttachmentView(id, name, ct, content.length);
    }

    @Override
    @Transactional(readOnly = true)
    public AttachmentDownload download(long actorId, long attachmentId) {
        Account u = scope.actor(actorId);
        Attachment a = attachments.byId(attachmentId)
            .orElseThrow(() -> BusinessException.notFound("附件不存在"));
        boolean ok = u.isAdmin()
            || Objects.equals(a.uploadedBy(), u.id())
            || (a.storeId() != null && scope.canAccessStore(u, a.storeId()) && !u.isInspector())
            || (u.isRegulator() && a.regionId() != null && Objects.equals(a.regionId(), u.regionId()));
        // 巡检员只能下载本人上传的附件；门店只能本店；监管员本片区。
        if (u.isInspector()) ok = Objects.equals(a.uploadedBy(), u.id());
        if (!ok) throw BusinessException.forbidden("无权下载该附件");
        if (!storage.exists(a.storedPath())) throw BusinessException.notFound("附件文件不存在");
        return new AttachmentDownload(a.fileName(), a.fileType(), storage.read(a.storedPath()));
    }
}
