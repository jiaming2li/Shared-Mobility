package com.mobility.location.geohash;

import com.mobility.common.util.GeoHashUtil;
import com.mobility.common.util.HaversineDistance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.geo.*;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class GeoHashIndexService {

    private final RedisTemplate<String, String> redisTemplate;
    private final int precision;

    private static final String GEO_KEY = "geo:vehicles";

    public GeoHashIndexService(
            RedisTemplate<String, String> redisTemplate,
            @Value("${location.geohash.precision:7}") int precision) {
        this.redisTemplate = redisTemplate;
        this.precision = precision;
    }

    /**
     * Indexes a vehicle location using GeoHash precision-7 grids.
     * Stores the vehicle in the center grid AND 3 adjacent grids
     * to eliminate boundary-miss errors during nearest-neighbor queries.
     */
    public void indexVehicle(String vehicleId, double latitude, double longitude,
                              Double speed, Double heading, Double batteryLevel) {
        String geohash7 = GeoHashUtil.encode(latitude, longitude, precision);

        redisTemplate.opsForGeo().add(GEO_KEY, new Point(longitude, latitude), vehicleId);

        String[] adjacentGrids = GeoHashUtil.getAdjacentGrids(geohash7);
        for (String grid : adjacentGrids) {
            redisTemplate.opsForSet().add("geo:grid:" + grid, vehicleId);
        }

        String hashKey = "geo:data:" + vehicleId;
        redisTemplate.opsForHash().put(hashKey, "lat", String.valueOf(latitude));
        redisTemplate.opsForHash().put(hashKey, "lon", String.valueOf(longitude));
        redisTemplate.opsForHash().put(hashKey, "geohash", geohash7);
        redisTemplate.opsForHash().put(hashKey, "timestamp", String.valueOf(Instant.now().toEpochMilli()));
        if (speed != null) {
            redisTemplate.opsForHash().put(hashKey, "speed", String.valueOf(speed));
        }
        if (heading != null) {
            redisTemplate.opsForHash().put(hashKey, "heading", String.valueOf(heading));
        }
        if (batteryLevel != null) {
            redisTemplate.opsForHash().put(hashKey, "battery", String.valueOf(batteryLevel));
        }
        redisTemplate.expire(hashKey, 24, TimeUnit.HOURS);
    }

    /**
     * Retrieves the current location of a vehicle from Redis.
     */
    public Optional<VehicleGeoEntry> getVehicleLocation(String vehicleId) {
        String hashKey = "geo:data:" + vehicleId;
        Map<Object, Object> data = redisTemplate.opsForHash().entries(hashKey);
        if (data == null || data.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(VehicleGeoEntry.builder()
                .vehicleId(vehicleId)
                .latitude(Double.parseDouble((String) data.get("lat")))
                .longitude(Double.parseDouble((String) data.get("lon")))
                .geohash((String) data.get("geohash"))
                .timestamp(Long.parseLong((String) data.get("timestamp")))
                .speed(data.get("speed") != null ? Double.parseDouble((String) data.get("speed")) : null)
                .heading(data.get("heading") != null ? Double.parseDouble((String) data.get("heading")) : null)
                .batteryLevel(data.get("battery") != null ? Double.parseDouble((String) data.get("battery")) : null)
                .build());
    }

    /**
     * Finds the nearest vehicles to a given point using overlapping grid regions.
     * Algorithm:
     * 1. Compute GeoHash of query point (precision-7)
     * 2. Get all vehicles from the center + 4 adjacent grids
     * 3. Query Redis GEORADIUS on all candidate grids
     * 4. Calculate Haversine distance for each candidate
     * 5. Sort by distance and deduplicate by vehicleId
     * 6. Return top-N results
     */
    public List<VehicleGeoEntry> findNearestVehicles(double latitude, double longitude,
                                                      double radiusKm, int limit) {
        String centerHash = GeoHashUtil.encode(latitude, longitude, precision);
        String[] adjacentGrids = GeoHashUtil.getAdjacentGrids(centerHash);

        Set<String> candidateVehicles = new HashSet<>();
        for (String grid : adjacentGrids) {
            Set<String> members = redisTemplate.opsForSet().members("geo:grid:" + grid);
            if (members != null) {
                candidateVehicles.addAll(members);
            }
        }

        if (candidateVehicles.isEmpty()) {
            List<Point> geoResults = redisTemplate.opsForGeo()
                    .radius(GEO_KEY,
                            new Circle(new Point(longitude, latitude), new Distance(radiusKm, Metrics.KILOMETERS)),
                            RedisGeoCommands.GeoRadiusCommandArgs.newGeoRadiusArgs()
                                    .includeDistance()
                                    .includeCoordinates()
                                    .sortAscending()
                                    .limit(limit * 4))
                    .getContent()
                    .stream()
                    .map(r -> r.getContent().getPoint())
                    .collect(Collectors.toList());

            List<VehicleGeoEntry> results = new ArrayList<>();
            for (Point p : geoResults) {
                List<GeoResult<RedisGeoCommands.GeoLocation<String>>> nearby = redisTemplate.opsForGeo()
                        .radius(GEO_KEY,
                                new Circle(p, new Distance(radiusKm, Metrics.KILOMETERS)),
                                RedisGeoCommands.GeoRadiusCommandArgs.newGeoRadiusArgs()
                                        .includeDistance()
                                        .includeCoordinates()
                                        .sortAscending())
                        .getContent();

                for (GeoResult<RedisGeoCommands.GeoLocation<String>> r : nearby) {
                    String vid = r.getContent().getName();
                    double dist = r.getDistance().getValue();
                    Point pt = r.getContent().getPoint();
                    if (pt != null) {
                        results.add(VehicleGeoEntry.builder()
                                .vehicleId(vid)
                                .latitude(pt.getY())
                                .longitude(pt.getX())
                                .distanceKm(dist)
                                .build());
                    }
                }
            }

            return results.stream()
                    .collect(Collectors.collectingAndThen(
                            Collectors.toMap(VehicleGeoEntry::getVehicleId, e -> e, (a, b) -> a),
                            map -> map.values().stream()
                                    .sorted(Comparator.comparing(VehicleGeoEntry::getDistanceKm))
                                    .limit(limit)
                                    .collect(Collectors.toList())
                    ));
        }

        List<VehicleGeoEntry> results = new ArrayList<>();
        for (String vehicleId : candidateVehicles) {
            Optional<VehicleGeoEntry> entryOpt = getVehicleLocation(vehicleId);
            entryOpt.ifPresent(entry -> {
                double dist = HaversineDistance.calculate(latitude, longitude,
                        entry.getLatitude(), entry.getLongitude());
                entry.setDistanceKm(dist);
                if (dist <= radiusKm) {
                    results.add(entry);
                }
            });
        }

        return results.stream()
                .sorted(Comparator.comparing(VehicleGeoEntry::getDistanceKm))
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Removes a vehicle from all geo indexes.
     */
    public void removeVehicle(String vehicleId) {
        redisTemplate.opsForGeo().remove(GEO_KEY, vehicleId);
        String hashKey = "geo:data:" + vehicleId;
        Map<Object, Object> data = redisTemplate.opsForHash().entries(hashKey);
        if (data.containsKey("geohash")) {
            String[] grids = GeoHashUtil.getAdjacentGrids((String) data.get("geohash"));
            for (String grid : grids) {
                redisTemplate.opsForSet().remove("geo:grid:" + grid, vehicleId);
            }
        }
        redisTemplate.delete(hashKey);
    }
}
