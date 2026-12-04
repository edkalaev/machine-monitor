package ru.machinemonitor.service;

import ru.machinemonitor.model.DeviceState;
import ru.machinemonitor.model.MachineStatus;
import ru.machinemonitor.model.Mode;

import java.util.function.LongSupplier;

// Чистая Java-логика имитации ESP32; в ЛР-7 заменим источником реальных данных.
final class DeviceSimulator {
    private final LongSupplier clock;
    private String deviceId;
    private int threshold;
    private Mode mode;
    private MachineStatus status;
    private boolean manualAlarm;
    private long workMs, idleMs, currentIdleMs, phaseMs, lastTick;

    DeviceSimulator(DeviceState saved, LongSupplier clock) {
        this.clock = clock;
        restore(saved);
    }

    private void restore(DeviceState s) {
        deviceId = s.deviceId();
        threshold = s.idleThresholdSeconds();
        mode = s.mode();
        status = s.machineStatus();
        manualAlarm = mode == Mode.MANUAL && s.manualAlarmOn();
        workMs = s.workTimeSeconds() * 1000;
        idleMs = s.idleTimeSeconds() * 1000;
        currentIdleMs = s.currentIdleSeconds() * 1000;
        phaseMs = 0;
        lastTick = clock.getAsLong();
    }

    void tick() {
        long now = clock.getAsLong();
        long elapsed = Math.max(0, now - lastTick);
        lastTick = now;
        phaseMs = (phaseMs + elapsed) % 2000;
        if (status == MachineStatus.RUNNING) {
            workMs += elapsed;
        } else {
            idleMs += elapsed;
            currentIdleMs += elapsed;
        }
    }

    void setMode(Mode next) {
        tick();
        if (mode != next) manualAlarm = false;
        mode = next;
    }

    void setMachineRunning(boolean running) {
        tick();
        status = running ? MachineStatus.RUNNING : MachineStatus.IDLE;
        if (running) currentIdleMs = 0;
    }

    void setManualAlarm(boolean enabled) {
        if (mode != Mode.MANUAL) throw new IllegalStateException("Alarm control requires MANUAL mode");
        tick();
        manualAlarm = enabled;
    }

    void reset() { restore(DeviceState.initial()); }

    DeviceState snapshot() {
        boolean running = status == MachineStatus.RUNNING;
        boolean alarm = false;
        boolean green = running;
        boolean red = false;
        switch (mode) {
            case AUTO -> {
                alarm = !running && currentIdleMs >= threshold * 1000L;
                red = !running && (!alarm || phaseMs % 1000 < 500);
            }
            case MANUAL -> { alarm = manualAlarm; red = manualAlarm; }
            case DEMO -> { green = phaseMs < 1000; red = !green; }
        }
        return new DeviceState(deviceId, mode, running ? 0 : 1, status,
                green, red, threshold, workMs / 1000, idleMs / 1000,
                currentIdleMs / 1000, alarm, manualAlarm);
    }
}
