package ru.machinemonitor.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.machinemonitor.model.DeviceState;
import ru.machinemonitor.model.Mode;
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
        return service.setMachineRunning(request.running());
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
    public DeviceState reset() { return service.reset(); }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    public record ModeRequest(Mode mode) { }
    public record MachineRequest(Boolean running) { }
    public record AlarmRequest(Boolean enabled) { }
}
