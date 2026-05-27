package com.mobility.common.constants;

public final class RedisKeys {
    private RedisKeys() {}

    public static final String GEO_VEHICLES = "geo:vehicles";
    public static final String GEO_GRID_PREFIX = "geo:grid:";
    public static final String VEHICLE_STATUS_PREFIX = "vehicle:status:";
    public static final String USER_SESSION_PREFIX = "user:session:";
    public static final String RATE_LIMIT_PREFIX = "rate:limit:";
}
