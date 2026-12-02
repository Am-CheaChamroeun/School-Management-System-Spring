package school_management_system.com.school_management_system.assignment;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.exception.ApiException;

/**
 * Keeps uploaded files in one directory under random names. Nothing a user types
 * becomes part of a path.
 */
@Component
public class FileStorage {

    private static final Logger log = LoggerFactory.getLogger(FileStorage.class);
    private static final Pattern KEY = Pattern.compile("[0-9a-f]{32}");

    private final Path root;

    public FileStorage(@Value("${app.files.directory}") String directory) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
    }

    /** Returns the key the content was stored under. */
    public String save(byte[] content) {
        String key = UUID.randomUUID().toString().replace("-", "");
        try {
            Files.createDirectories(root);
            Files.write(resolve(key), content, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new UncheckedIOException("The file could not be stored", e);
        }
        return key;
    }

    public byte[] read(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (NoSuchFileException e) {
            log.error("Stored file {} is missing", key);
            throw ApiException.notFound("The file is no longer available");
        } catch (IOException e) {
            throw new UncheckedIOException("The file could not be read", e);
        }
    }

    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            // Nothing refers to it any more; leave it for manual clean-up.
            log.warn("Stored file {} could not be removed: {}", key, e.getClass().getSimpleName());
        }
    }

    /** Keys of the stored files last written before the given moment. Other files are ignored. */
    List<String> keysWrittenBefore(Instant cutoff) {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(root)) {
            return files
                    .filter(file -> KEY.matcher(file.getFileName().toString()).matches())
                    .filter(file -> file.toFile().lastModified() < cutoff.toEpochMilli())
                    .map(file -> file.getFileName().toString())
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("The upload directory could not be listed", e);
        }
    }

    private Path resolve(String key) {
        if (!KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Not a storage key");
        }
        return root.resolve(key);
    }
}
