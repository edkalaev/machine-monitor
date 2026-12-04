package ru.machinemonitor.model;

// Снимок STATE. Jackson преобразует имена в snake_case.
public record DeviceState(
        String deviceId, Mode mode, int inputSignal, MachineStatus machineStatus,
        boolean greenLed, boolean redLed, int idleThresholdSeconds,
        long workTimeSeconds, long idleTimeSeconds, long currentIdleSeconds,
        boolean alarmOn, boolean manualAlarmOn) {

    public static DeviceState initial() {
        return new DeviceState("CNC-01", Mode.AUTO, 0, MachineStatus.RUNNING,
                true, false, 10, 0, 0, 0, false, false);
    }
}
