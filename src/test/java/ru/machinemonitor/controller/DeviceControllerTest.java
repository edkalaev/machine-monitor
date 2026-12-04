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
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:lr6;MODE=MySQL;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
    }
    @BeforeEach void reset() throws Exception {
        mvc.perform(post("/api/reset")).andExpect(status().isOk());
    }
    @Test void readsAndChangesPersistedState() throws Exception {
        mvc.perform(get("/api/status")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.device_id").value("CNC-01"));
        mvc.perform(post("/api/mode").contentType("application/json").content("{\"mode\":\"MANUAL\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.mode").value("MANUAL"));
        mvc.perform(post("/api/alarm").contentType("application/json").content("{\"enabled\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.alarm_on").value(true));
        mvc.perform(get("/api/status")).andExpect(jsonPath("$.mode").value("MANUAL"));
        mvc.perform(post("/api/machine").contentType("application/json").content("{\"running\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.input_signal").value(1));
    }
    @Test void recordsHistoryAndCommands() throws Exception {
        mvc.perform(post("/api/mode").contentType("application/json").content("{\"mode\":\"MANUAL\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/history?limit=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].state.mode").value("MANUAL"))
                .andExpect(jsonPath("$[0].recorded_at").exists());
        mvc.perform(get("/api/commands?limit=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].command").value("SET_MODE"))
                .andExpect(jsonPath("$[0].value").value("MANUAL"));
        mvc.perform(get("/api/history?limit=0")).andExpect(status().isBadRequest());
    }
    @Test void acceptsStateSnapshot() throws Exception {
        String body = """
                {"device_id":"CNC-01","mode":"AUTO","input_signal":0,"machine_status":"RUNNING",
                "green_led":true,"red_led":false,"idle_threshold_seconds":10,"work_time_seconds":55,
                "idle_time_seconds":7,"current_idle_seconds":0,"alarm_on":false,"manual_alarm_on":false}
                """;
        mvc.perform(post("/api/state").contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.work_time_seconds").value(55));
        mvc.perform(get("/api/status")).andExpect(jsonPath("$.idle_time_seconds").value(7));
        mvc.perform(post("/api/state").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
    }
    @Test void rejectsInvalidCommands() throws Exception {
        mvc.perform(post("/api/mode").contentType("application/json").content("{\"mode\":\"TEST\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/mode").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/alarm").contentType("application/json").content("{\"enabled\":true}"))
                .andExpect(status().isConflict());
    }
}
