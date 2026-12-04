package ru.machinemonitor.storage;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import ru.machinemonitor.model.DeviceState;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;

@Repository
public class StateStorage {
    private final ObjectMapper mapper;
    private final Path path;

    public StateStorage(ObjectMapper mapper, @Value("${app.state-file}") String filename) {
        this.mapper = mapper;
        this.path = Path.of(filename).toAbsolutePath().normalize();
    }

    public DeviceState loadOrCreate() {
        if (!Files.exists(path)) save(DeviceState.initial());
        return read();
    }

    public DeviceState read() {
        try {
            return mapper.readValue(path.toFile(), DeviceState.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        }
    }

    public void save(DeviceState state) {
        // Сначала записываем временный файл, затем заменяем state.json.
        Path temp = null;
        try {
            Files.createDirectories(path.getParent());
            temp = Files.createTempFile(path.getParent(), "state-", ".tmp");
            mapper.writerWithDefaultPrettyPrinter().writeValue(temp.toFile(), state);
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot save " + path, e);
        } finally {
            if (temp != null) {
                try { Files.deleteIfExists(temp); } catch (IOException ignored) { }
            }
        }
    }
}
