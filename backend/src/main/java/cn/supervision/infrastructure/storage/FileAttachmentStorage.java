package cn.supervision.infrastructure.storage;

import cn.supervision.domain.port.AttachmentStorage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class FileAttachmentStorage implements AttachmentStorage {
    private final Path imageDir;
    public FileAttachmentStorage(@Value("${app.image-dir:./data/images}") String imageDir) {
        this.imageDir = Path.of(imageDir);
    }
    @Override public String store(byte[] content, String extension) {
        try {
            Files.createDirectories(imageDir);
            Path dest = imageDir.resolve(UUID.randomUUID() + "." + extension);
            Files.write(dest, content);
            return dest.toString();
        } catch (IOException e) {
            throw new UncheckedIOException("附件保存失败", e);
        }
    }
    @Override public byte[] read(String storedPath) {
        try {
            return Files.readAllBytes(Path.of(storedPath));
        } catch (IOException e) {
            throw new UncheckedIOException("附件读取失败", e);
        }
    }
    @Override public boolean exists(String storedPath) {
        return storedPath != null && Files.exists(Path.of(storedPath));
    }
}
