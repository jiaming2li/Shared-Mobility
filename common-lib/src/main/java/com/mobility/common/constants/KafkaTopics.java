package com.mobility.common.constants;

public final class KafkaTopics {
    private KafkaTopics() {}

    public static final String VEHICLE_LOCATION_UPDATES = "vehicle-location-updates";
    public static final String VEHICLE_STATUS_CHANGES = "vehicle-status-changes";
    public static final String RIDE_EVENTS = "ride-events";
    public static final String PAYMENT_EVENTS = "payment-events";
    public static final String DLQ_TOPIC = "vehicle-location-updates-dlq";
}
