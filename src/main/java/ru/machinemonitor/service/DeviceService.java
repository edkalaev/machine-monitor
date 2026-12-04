package ru.machinemonitor.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import ru.machinemonitor.model.*;
import ru.machinemonitor.storage.StateStorage;

import java.util.List;
import java.util.function.LongSupplier;

@Service
public class DeviceService {
    private final StateStorage storage;
    private final LongSupplier clock = () -> System.nanoTime() / 1_000_000;
    private DeviceSimulator simulator;
    private DeviceState lastSaved;

    public DeviceService(StateStorage storage) {
        this.storage = storage;
        lastSaved = storage.loadOrCreate();
        simulator = new DeviceSimulator(lastSaved, clock);
        persist();
    }

    @Scheduled(fixedDelay = 250)
    public synchronized void tick() {
        simulator.tick();
        persist();
    }

    public synchronized DeviceState getStatus() { return storage.read(); }
    public synchronized List<StateRecord> history(int limit) { return storage.history(limit); }
    public synchronized List<CommandRecord> commands(int limit) { return storage.commands(limit); }

    public synchronized DeviceState setMode(Mode mode) {
        return command("SET_MODE", mode.name(), () -> simulator.setMode(mode));
    }

    public synchronized DeviceState setMachineRunning(boolean running) {
        return command("SET_MACHINE", Boolean.toString(running), () -> simulator.setMachineRunning(running));
    }

    public synchronized DeviceState setManualAlarm(boolean enabled) {
        return command("SET_ALARM", Boolean.toString(enabled), () -> simulator.setManualAlarm(enabled));
    }

    // Сброс обнуляет счётчики, но не удаляет журнал.
    public synchronized DeviceState reset() {
        return command("RESET", "true", () -> simulator.reset());
    }

    // Приём тестового полного STATE. Реальная ESP32 будет подключена в ЛР-7.
    public synchronized DeviceState updateState(DeviceState state) {
        storage.save(state);
        lastSaved = state;
        simulator = new DeviceSimulator(state, clock);
        return state;
    }

    private DeviceState command(String name, String value, Runnable action) {
        action.run();
        DeviceState next = simulator.snapshot();
        try {
            storage.saveCommand(next, name, value);
        } catch (RuntimeException e) {
            simulator = new DeviceSimulator(lastSaved, clock);
            throw e;
        }
        lastSaved = next;
        return next;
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
