package ru.machinemonitor.model;

// Запрошенные настройки отдельно от подтверждённой телеметрии.
public record DeviceControl(Mode mode, boolean manualAlarmOn, boolean online) { }
