package com.mobility.location.geohash;

import com.mobility.common.util.GeoHashUtil;
import com.mobility.common.util.HaversineDistance;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class GeoHashTest {

    @Test
    void testGeoHashEncode() {
        String hash = GeoHashUtil.encode(40.7128, -74.0060, 7);
        assertNotNull(hash);
        assertEquals(7, hash.length());
    }

    @Test
    void testGeoHashNeighbourGrids() {
        String hash = GeoHashUtil.encode(40.7128, -74.0060, 7);
        String[] neighbours = GeoHashUtil.getNeighbourHashes(hash);
        assertNotNull(neighbours);
        assertEquals(4, neighbours.length);
    }

    @Test
    void testAdjacentGrids() {
        String hash = GeoHashUtil.encode(40.7128, -74.0060, 7);
        String[] grids = GeoHashUtil.getAdjacentGrids(hash);
        assertNotNull(grids);
        assertEquals(5, grids.length);
        assertEquals(hash, grids[0]);
    }

    @Test
    void testHaversineDistance() {
        double distance = HaversineDistance.calculate(
                40.7128, -74.0060,
                40.7580, -73.9855
        );
        assertTrue(distance > 0 && distance < 10);
    }

    @Test
    void testGeoHashPrecision() {
        String p5 = GeoHashUtil.encode(40.7128, -74.0060, 5);
        String p7 = GeoHashUtil.encode(40.7128, -74.0060, 7);
        String p9 = GeoHashUtil.encode(40.7128, -74.0060, 9);

        assertEquals(5, p5.length());
        assertEquals(7, p7.length());
        assertEquals(9, p9.length());

        assertTrue(p7.startsWith(p5));
        assertTrue(p9.startsWith(p7));
    }
}
