package ru.machinemonitor.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class DeviceControllerTest {
    @Autowired MockMvc mvc;
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:lr7;MODE=MySQL;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
    }
    private String snapshot(String mode, boolean manual) {
        return """
                {"device_id":"CNC-01","mode":"%s","input_signal":0,"machine_status":"RUNNING",
                "green_led":true,"red_led":%s,"idle_threshold_seconds":10,"work_time_seconds":55,
                "idle_time_seconds":7,"current_idle_seconds":0,"alarm_on":%s,"manual_alarm_on":%s}
                """.formatted(mode, manual, manual, manual);
    }
    @BeforeEach void prepare() throws Exception {
        mvc.perform(post("/api/mode").contentType("application/json").content("{\"mode\":\"AUTO\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/state").contentType("application/json").content(snapshot("AUTO", false)))
                .andExpect(status().isOk());
    }
    @Test void requestedModeDoesNotChangeActualUntilDeviceReports() throws Exception {
        mvc.perform(post("/api/mode").contentType("application/json").content("{\"mode\":\"MANUAL\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.mode").value("AUTO"));
        mvc.perform(get("/api/device/control")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("MANUAL")).andExpect(jsonPath("$.online").value(true));
        mvc.perform(post("/api/state").contentType("application/json").content(snapshot("MANUAL", false)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/status")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("MANUAL")).andExpect(jsonPath("$.work_time_seconds").value(55));
        mvc.perform(get("/api/history?limit=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].state.mode").value("MANUAL"));
        mvc.perform(get("/api/commands?limit=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].command").value("REQUEST_MODE"))
                .andExpect(jsonPath("$[0].value").value("MANUAL"));
    }
    @Test void alarmIsRequestedAndReportedSeparately() throws Exception {
        mvc.perform(post("/api/mode").contentType("application/json").content("{\"mode\":\"MANUAL\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/alarm").contentType("application/json").content("{\"enabled\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.alarm_on").value(false));
        mvc.perform(get("/api/device/control")).andExpect(jsonPath("$.manual_alarm_on").value(true));
        mvc.perform(post("/api/state").contentType("application/json").content(snapshot("MANUAL", true)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/status")).andExpect(jsonPath("$.alarm_on").value(true));
    }
    @Test void rejectsInvalidAndSimulatorCommands() throws Exception {
        mvc.perform(post("/api/mode").contentType("application/json").content("{\"mode\":\"TEST\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/state").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/alarm").contentType("application/json").content("{\"enabled\":true}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/machine").contentType("application/json").content("{\"running\":false}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/reset")).andExpect(status().isConflict());
    }
}
