package ru.machinemonitor.service;

import org.junit.jupiter.api.Test;
import ru.machinemonitor.model.DeviceState;
import ru.machinemonitor.model.MachineStatus;
import ru.machinemonitor.model.Mode;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class DeviceSimulatorTest {
    private final AtomicLong clock = new AtomicLong();
    private final DeviceSimulator simulator = new DeviceSimulator(DeviceState.initial(), clock::get);
    private void advance(long ms) { clock.addAndGet(ms); simulator.tick(); }

    @Test void countsWorkAndIdleAndRaisesAlarm() {
        advance(15000);
        simulator.setMachineRunning(false);
        advance(9999);
        assertFalse(simulator.snapshot().alarmOn());
        advance(1);
        assertTrue(simulator.snapshot().alarmOn());
        assertEquals(10, simulator.snapshot().currentIdleSeconds());
        assertEquals(15, simulator.snapshot().workTimeSeconds());
        boolean red = simulator.snapshot().redLed();
        advance(500);
        assertNotEquals(red, simulator.snapshot().redLed());
        simulator.setMachineRunning(true);
        assertEquals(0, simulator.snapshot().currentIdleSeconds());
        assertEquals(10, simulator.snapshot().idleTimeSeconds());
        assertFalse(simulator.snapshot().alarmOn());
        assertTrue(simulator.snapshot().greenLed());
    }

    @Test void manualAndDemoAndReset() {
        assertThrows(IllegalStateException.class, () -> simulator.setManualAlarm(true));
        simulator.setMode(Mode.MANUAL);
        simulator.setManualAlarm(true);
        assertTrue(simulator.snapshot().alarmOn());
        assertTrue(simulator.snapshot().redLed());
        simulator.setMode(Mode.DEMO);
        assertFalse(simulator.snapshot().manualAlarmOn());
        assertFalse(simulator.snapshot().alarmOn());
        boolean green = simulator.snapshot().greenLed();
        advance(1000);
        assertNotEquals(green, simulator.snapshot().greenLed());
        assertEquals(MachineStatus.RUNNING, simulator.snapshot().machineStatus());
        simulator.reset();
        assertEquals(DeviceState.initial(), simulator.snapshot());
    }

    @Test void restoresSavedStateWithoutCountingOfflineTime() {
        advance(3000);
        simulator.setMachineRunning(false);
        advance(12000);
        DeviceState saved = simulator.snapshot();
        clock.addAndGet(60000);
        DeviceSimulator restored = new DeviceSimulator(saved, clock::get);
        assertEquals(3, restored.snapshot().workTimeSeconds());
        assertEquals(12, restored.snapshot().idleTimeSeconds());
        assertTrue(restored.snapshot().alarmOn());
    }
}
