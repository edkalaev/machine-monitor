package ru.machinemonitor.storage;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.machinemonitor.model.*;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class StateStorage {
    private static final String DEVICE = "CNC-01";
    private static final String SELECT_STATES = """
            SELECT s.*, d.device_id AS device_code
            FROM states s JOIN devices d ON d.id = s.device_id
            WHERE d.device_id = ? ORDER BY s.id DESC LIMIT ?
            """;
    private final JdbcTemplate jdbc;

    public StateStorage(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public DeviceState loadOrCreate() {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM devices WHERE device_id = ?", Long.class, DEVICE) == 0) {
            jdbc.update("INSERT INTO devices(device_id, name) VALUES (?, ?)", DEVICE, "Станок CNC-01");
        }
        List<StateRecord> history = history(1);
        if (!history.isEmpty()) return history.getFirst().state();
        DeviceState initial = DeviceState.initial();
        insertState(initial);
        return initial;
    }

    public DeviceState read() {
        return history(1).getFirst().state();
    }

    public List<StateRecord> history(int limit) {
        return jdbc.query(SELECT_STATES, STATE_MAPPER, DEVICE, limit);
    }

    public List<CommandRecord> commands(int limit) {
        return jdbc.query("""
                SELECT c.id, c.recorded_at, d.device_id, c.command, c.command_value
                FROM commands c JOIN devices d ON d.id = c.device_id
                WHERE d.device_id = ? ORDER BY c.id DESC LIMIT ?
                """, (rs, n) -> new CommandRecord(rs.getLong("id"),
                rs.getTimestamp("recorded_at").toInstant(), rs.getString("device_id"),
                rs.getString("command"), rs.getString("command_value")), DEVICE, limit);
    }

    @Transactional
    public void save(DeviceState state) {
        insertState(state);
    }

    // Команда и её результат фиксируются атомарно в одной транзакции.
    @Transactional
    public void saveCommand(DeviceState state, String command, String value) {
        jdbc.update("INSERT INTO commands(device_id, command, command_value) VALUES (?, ?, ?)",
                deviceKey(state.deviceId()), command, value);
        insertState(state);
    }

    // В ЛР-7 команда фиксируется отдельно от фактического STATE.
    public void recordCommand(String command, String value) {
        jdbc.update("INSERT INTO commands(device_id, command, command_value) VALUES (?, ?, ?)",
                deviceKey(DEVICE), command, value);
    }

    public List<CommandRecord> latestRequested(String command, long afterId) {
        return jdbc.query("""
                SELECT c.id, c.recorded_at, d.device_id, c.command, c.command_value
                FROM commands c JOIN devices d ON d.id = c.device_id
                WHERE d.device_id = ? AND c.command = ? AND c.id > ?
                ORDER BY c.id DESC LIMIT 1
                """, (rs, n) -> new CommandRecord(rs.getLong("id"),
                rs.getTimestamp("recorded_at").toInstant(), rs.getString("device_id"),
                rs.getString("command"), rs.getString("command_value")), DEVICE, command, afterId);
    }

    private long deviceKey(String deviceId) {
        return jdbc.queryForObject("SELECT id FROM devices WHERE device_id = ?", Long.class, deviceId);
    }

    private void insertState(DeviceState s) {
        jdbc.update("""
                INSERT INTO states(device_id, mode, input_signal, machine_status, green_led, red_led,
                    idle_threshold_seconds, work_time_seconds, idle_time_seconds, current_idle_seconds,
                    alarm_on, manual_alarm_on)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, deviceKey(s.deviceId()), s.mode().name(), s.inputSignal(), s.machineStatus().name(),
                s.greenLed(), s.redLed(), s.idleThresholdSeconds(), s.workTimeSeconds(), s.idleTimeSeconds(),
                s.currentIdleSeconds(), s.alarmOn(), s.manualAlarmOn());
    }

    private static final RowMapper<StateRecord> STATE_MAPPER = (rs, n) ->
            new StateRecord(rs.getLong("id"), rs.getTimestamp("recorded_at").toInstant(), mapState(rs));

    private static DeviceState mapState(ResultSet rs) throws SQLException {
        return new DeviceState(rs.getString("device_code"), Mode.valueOf(rs.getString("mode")),
                rs.getInt("input_signal"), MachineStatus.valueOf(rs.getString("machine_status")),
                rs.getBoolean("green_led"), rs.getBoolean("red_led"), rs.getInt("idle_threshold_seconds"),
                rs.getLong("work_time_seconds"), rs.getLong("idle_time_seconds"),
                rs.getLong("current_idle_seconds"), rs.getBoolean("alarm_on"), rs.getBoolean("manual_alarm_on"));
    }
}
