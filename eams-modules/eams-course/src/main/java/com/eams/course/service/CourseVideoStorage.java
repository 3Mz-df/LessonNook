package com.eams.course.service;

import com.eams.common.enums.ResultCode;
import com.eams.common.exception.BizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Component
public class CourseVideoStorage {
    private static final Pattern VIDEO_KEY = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private final Path directory;

    public CourseVideoStorage(@Value("${eams.course.video-dir}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    public String save(MultipartFile file) {
        String key = UUID.randomUUID().toString();
        Path created = null;
        try (var input = file.getInputStream()) {
            // 检查 MP4 的文件头。视频的存储文件名由服务端生成。
            byte[] header = input.readNBytes(12);
            if (!hasMp4Header(header, file.getSize())) {
                throw new BizException(ResultCode.VALIDATE_FAILED, "请上传有效的 MP4 视频");
            }
            Files.createDirectories(directory);
            created = Files.createFile(videoPath(key));
            try (var output = Files.newOutputStream(created)) {
                output.write(header);
                input.transferTo(output);
            }
            return key;
        } catch (IOException exception) {
            if (created != null) delete(key);
            log.error("课节视频保存失败", exception);
            throw new BizException(ResultCode.SYSTEM_ERROR, "视频保存失败，请稍后重试");
        }
    }

    public Optional<Resource> find(String key) {
        if (key == null || !VIDEO_KEY.matcher(key).matches()) return Optional.empty();
        Path path = videoPath(key);
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return Optional.empty();
        return Optional.of(new FileSystemResource(path));
    }

    public void delete(String key) {
        if (key == null || !VIDEO_KEY.matcher(key).matches()) return;
        try {
            Files.deleteIfExists(videoPath(key));
        } catch (IOException exception) {
            log.warn("未能清理课节视频 {}", key, exception);
        }
    }

    private Path videoPath(String key) {
        return directory.resolve(key + ".mp4");
    }

    private static boolean hasMp4Header(byte[] header, long size) {
        if (header.length < 12 || header[4] != 'f' || header[5] != 't' || header[6] != 'y' || header[7] != 'p') {
            return false;
        }
        long boxSize = Integer.toUnsignedLong(ByteBuffer.wrap(header).getInt());
        return boxSize >= 16 && boxSize < size;
    }
}
