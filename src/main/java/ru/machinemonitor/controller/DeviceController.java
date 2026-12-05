package ru.machinemonitor.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.machinemonitor.model.*;
import java.util.List;
import ru.machinemonitor.service.DeviceService;

@RestController
@RequestMapping(value = "/api", produces = MediaType.APPLICATION_JSON_VALUE)
public class DeviceController {
    private final DeviceService service;

    public DeviceController(DeviceService service) { this.service = service; }

    @GetMapping("/status")
    public DeviceState getStatus() { return service.getStatus(); }

    @PostMapping(value = "/mode", consumes = MediaType.APPLICATION_JSON_VALUE)
    public DeviceState setMode(@RequestBody ModeRequest request) {
        if (request.mode() == null) throw badRequest("mode is required");
        return service.setMode(request.mode());
    }

    @PostMapping(value = "/machine", consumes = MediaType.APPLICATION_JSON_VALUE)
    public DeviceState setMachine(@RequestBody MachineRequest request) {
        if (request.running() == null) throw badRequest("running is required");
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Change the physical or Wokwi sensor instead");
    }

    @PostMapping(value = "/alarm", consumes = MediaType.APPLICATION_JSON_VALUE)
    public DeviceState setAlarm(@RequestBody AlarmRequest request) {
        if (request.enabled() == null) throw badRequest("enabled is required");
        try {
            return service.setManualAlarm(request.enabled());
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage());
        }
    }

    @PostMapping("/reset")
    public DeviceState reset() {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Restart ESP32 to reset its counters");
    }

    @GetMapping("/device/control")
    public DeviceControl control() { return service.control(); }

    @GetMapping("/history")
    public List<StateRecord> history(@RequestParam(defaultValue = "30") int limit) {
        return service.history(validateLimit(limit));
    }

    @GetMapping("/commands")
    public List<CommandRecord> commands(@RequestParam(defaultValue = "20") int limit) {
        return service.commands(validateLimit(limit));
    }

    @PostMapping(value = "/state", consumes = MediaType.APPLICATION_JSON_VALUE)
    public DeviceState updateState(@RequestBody DeviceState state) {
        if (!"CNC-01".equals(state.deviceId()) || state.mode() == null || state.machineStatus() == null
                || state.inputSignal() != (state.machineStatus() == MachineStatus.RUNNING ? 0 : 1)
                || state.idleThresholdSeconds() < 1 || state.idleThresholdSeconds() > 86400
                || state.workTimeSeconds() < 0 || state.workTimeSeconds() > Long.MAX_VALUE / 1000
                || state.idleTimeSeconds() < 0 || state.idleTimeSeconds() > Long.MAX_VALUE / 1000
                || state.currentIdleSeconds() < 0 || state.currentIdleSeconds() > state.idleTimeSeconds()
                || (state.machineStatus() == MachineStatus.RUNNING && state.currentIdleSeconds() != 0)) {
            throw badRequest("Invalid device state");
        }
        return service.updateState(state);
    }

    private int validateLimit(int limit) {
        if (limit < 1 || limit > 200) throw badRequest("limit must be between 1 and 200");
        return limit;
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    public record ModeRequest(Mode mode) { }
    public record MachineRequest(Boolean running) { }
    public record AlarmRequest(Boolean enabled) { }
}
