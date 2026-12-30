package cn.supervision.application.port.in;
import cn.supervision.application.command.UploadCommand;
import cn.supervision.application.dto.AttachmentDownload;
import cn.supervision.application.dto.AttachmentView;
public interface AttachmentUseCase {
    AttachmentView upload(long actorId, UploadCommand command);
    AttachmentDownload download(long actorId, long attachmentId);
}
