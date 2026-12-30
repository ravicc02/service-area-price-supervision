package cn.supervision.infrastructure.persistence;

import cn.supervision.domain.model.Attachment;
import cn.supervision.domain.port.AttachmentRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAttachmentRepository implements AttachmentRepository {
    private final JdbcTemplate jdbc;
    public JdbcAttachmentRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override public Optional<Attachment> byId(long id) {
        return jdbc.query("SELECT * FROM attachments WHERE id=?",
            (rs, n) -> new Attachment(rs.getLong("id"), rs.getString("file_name"),
                rs.getString("file_type"), rs.getLong("file_size"), rs.getString("stored_path"),
                JdbcSupport.lng(rs, "uploaded_by"), JdbcSupport.lng(rs, "store_id"),
                JdbcSupport.lng(rs, "region_id"), JdbcSupport.ldt(rs, "created_at")), id)
            .stream().findFirst();
    }
    @Override public boolean exists(long id) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM attachments WHERE id=?", Long.class, id);
        return n != null && n > 0;
    }
    @Override public long insert(String fileName, String fileType, long fileSize, String storedPath,
                                 long uploadedBy, Long storeId, Long regionId) {
        return JdbcSupport.insert(jdbc,
            "INSERT INTO attachments(file_name,file_type,file_size,stored_path,uploaded_by,store_id,"
                + "region_id,created_at) VALUES(?,?,?,?,?,?,?,?)",
            fileName, fileType, fileSize, storedPath, uploadedBy, storeId, regionId,
            JdbcSupport.ts(LocalDateTime.now()));
    }
    @Override public void link(List<Long> ids, Long storeId, Long regionId) {
        for (Long id : ids)
            jdbc.update("UPDATE attachments SET store_id=COALESCE(?,store_id),"
                + "region_id=COALESCE(?,region_id) WHERE id=?", storeId, regionId, id);
    }
}
