CREATE TABLE IF NOT EXISTS devices (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL
);

CREATE TABLE IF NOT EXISTS states (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_id BIGINT NOT NULL,
    mode VARCHAR(16) NOT NULL,
    input_signal INT NOT NULL,
    machine_status VARCHAR(16) NOT NULL,
    green_led BOOLEAN NOT NULL,
    red_led BOOLEAN NOT NULL,
    idle_threshold_seconds INT NOT NULL,
    work_time_seconds BIGINT NOT NULL,
    idle_time_seconds BIGINT NOT NULL,
    current_idle_seconds BIGINT NOT NULL,
    alarm_on BOOLEAN NOT NULL,
    manual_alarm_on BOOLEAN NOT NULL,
    recorded_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_states_device FOREIGN KEY (device_id) REFERENCES devices(id)
);

CREATE TABLE IF NOT EXISTS commands (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_id BIGINT NOT NULL,
    command VARCHAR(32) NOT NULL,
    command_value VARCHAR(128) NOT NULL,
    recorded_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_commands_device FOREIGN KEY (device_id) REFERENCES devices(id)
);
