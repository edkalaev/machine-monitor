package ru.machinemonitor.model;

import java.time.Instant;

public record CommandRecord(long id, Instant recordedAt, String deviceId,
                            String command, String value) { }
