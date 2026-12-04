package ru.machinemonitor.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class DeviceControllerTest {
    private static final Path FILE = testFile();
    @Autowired MockMvc mvc;
    private static Path testFile() {
        try { return Files.createTempDirectory("machine-monitor-test-").resolve("state.json"); }
        catch (IOException e) { throw new IllegalStateException(e); }
    }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("app.state-file", FILE::toString);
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
    @Test void rejectsInvalidCommands() throws Exception {
        mvc.perform(post("/api/mode").contentType("application/json").content("{\"mode\":\"TEST\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/mode").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/alarm").contentType("application/json").content("{\"enabled\":true}"))
                .andExpect(status().isConflict());
    }
}
