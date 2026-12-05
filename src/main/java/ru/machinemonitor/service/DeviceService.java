package ru.machinemonitor.service;

import org.springframework.stereotype.Service;
import ru.machinemonitor.model.*;
import ru.machinemonitor.storage.StateStorage;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class DeviceService {
    private final StateStorage storage;
    private Mode desiredMode = Mode.AUTO;
    private boolean desiredAlarm;
    private boolean received;
    private long lastContact;

    public DeviceService(StateStorage storage) {
        this.storage = storage;
        storage.loadOrCreate();
        var modes = storage.latestRequested("REQUEST_MODE", 0);
        long modeId = 0;
        if (!modes.isEmpty()) {
            var command = modes.getFirst();
            desiredMode = Mode.valueOf(command.value());
            modeId = command.id();
        }
        var alarms = storage.latestRequested("REQUEST_ALARM", modeId);
        desiredAlarm = desiredMode == Mode.MANUAL && !alarms.isEmpty()
                && Boolean.parseBoolean(alarms.getFirst().value());
    }

    public synchronized DeviceState getStatus() { return storage.read(); }
    public synchronized List<StateRecord> history(int limit) { return storage.history(limit); }
    public synchronized List<CommandRecord> commands(int limit) { return storage.commands(limit); }

    public synchronized DeviceControl control() {
        boolean online = received && System.nanoTime() - lastContact < TimeUnit.SECONDS.toNanos(20);
        return new DeviceControl(desiredMode, desiredAlarm, online);
    }

    public synchronized DeviceState setMode(Mode mode) {
        // Повторный запрос режима тоже сбрасывает ручную сигнализацию.
        storage.recordCommand("REQUEST_MODE", mode.name());
        desiredMode = mode;
        desiredAlarm = false;
        return storage.read(); // Пока ESP32 не ответила, фактическое состояние не меняется.
    }

    public synchronized DeviceState setManualAlarm(boolean enabled) {
        if (desiredMode != Mode.MANUAL) throw new IllegalStateException("MANUAL mode required");
        storage.recordCommand("REQUEST_ALARM", Boolean.toString(enabled));
        desiredAlarm = enabled;
        return storage.read();
    }

    public synchronized DeviceState updateState(DeviceState state) {
        storage.save(state);
        lastContact = System.nanoTime();
        received = true;
        return state;
    }
}
