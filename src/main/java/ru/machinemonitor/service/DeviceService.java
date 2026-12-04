package ru.machinemonitor.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import ru.machinemonitor.model.DeviceState;
import ru.machinemonitor.model.Mode;
import ru.machinemonitor.storage.StateStorage;

@Service
public class DeviceService {
    private final StateStorage storage;
    private final DeviceSimulator simulator;
    private DeviceState lastSaved;

    public DeviceService(StateStorage storage) {
        this.storage = storage;
        lastSaved = storage.loadOrCreate();
        simulator = new DeviceSimulator(lastSaved, () -> System.nanoTime() / 1_000_000);
        persist();
    }

    // Все операции синхронизированы: таймер и HTTP-запросы не конфликтуют.
    @Scheduled(fixedDelay = 250)
    public synchronized void tick() {
        simulator.tick();
        persist();
    }

    public synchronized DeviceState getStatus() {
        return storage.read();
    }

    public synchronized DeviceState setMode(Mode mode) {
        simulator.setMode(mode);
        return persist();
    }

    public synchronized DeviceState setMachineRunning(boolean running) {
        simulator.setMachineRunning(running);
        return persist();
    }

    public synchronized DeviceState setManualAlarm(boolean enabled) {
        simulator.setManualAlarm(enabled);
        return persist();
    }

    public synchronized DeviceState reset() {
        simulator.reset();
        return persist();
    }

    private DeviceState persist() {
        DeviceState state = simulator.snapshot();
        if (!state.equals(lastSaved)) {
            storage.save(state);
            lastSaved = state;
        }
        return state;
    }
}
