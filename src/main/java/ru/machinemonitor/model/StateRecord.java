package ru.machinemonitor.model;

import java.time.Instant;

public record StateRecord(long id, Instant recordedAt, DeviceState state) { }
