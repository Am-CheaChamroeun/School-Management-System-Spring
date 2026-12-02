package school_management_system.com.school_management_system.assignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OrphanFileCleanupTest {

    @TempDir
    Path directory;

    private final AttachmentRepository repository = mock(AttachmentRepository.class);

    @Test
    void onlyOldStoredFilesWithoutARecordAreRemovedAndOnlyWhenSwitchedOn() throws IOException {
        FileStorage storage = new FileStorage(directory.toString());
        String kept = storage.save(new byte[] {1});
        String orphan = storage.save(new byte[] {2});
        String recent = storage.save(new byte[] {3});
        Path unrelated = Files.writeString(directory.resolve("notes.txt"), "not ours");
        age(kept);
        age(orphan);
        Files.setLastModifiedTime(unrelated, FileTime.from(Instant.now().minus(Duration.ofDays(3))));
        when(repository.findStoredKeys(anyCollection())).thenReturn(List.of(kept));

        assertThat(cleanup(storage, false).run()).containsExactly(orphan);
        assertThat(directory.resolve(orphan)).exists();

        assertThat(cleanup(storage, true).run()).containsExactly(orphan);
        assertThat(directory.resolve(orphan)).doesNotExist();
        assertThat(List.of(directory.resolve(kept), directory.resolve(recent), unrelated))
                .allSatisfy(file -> assertThat(file).exists());
    }

    private OrphanFileCleanup cleanup(FileStorage storage, boolean delete) {
        return new OrphanFileCleanup(storage, repository, Clock.systemUTC(), delete);
    }

    private void age(String key) throws IOException {
        Files.setLastModifiedTime(directory.resolve(key),
                FileTime.from(Instant.now().minus(Duration.ofDays(2))));
    }
}
