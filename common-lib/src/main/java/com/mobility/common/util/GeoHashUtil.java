package com.mobility.common.util;

public final class GeoHashUtil {

    private static final String BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz";
    private static final int[] BITS = { 16, 8, 4, 2, 1 };

    private GeoHashUtil() {}

    public static String encode(double latitude, double longitude, int precision) {
        if (precision < 1 || precision > 12) {
            throw new IllegalArgumentException("Precision must be between 1 and 12");
        }
        if (latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Latitude must be between -90 and 90");
        }
        if (longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Longitude must be between -180 and 180");
        }

        double minLat = -90.0, maxLat = 90.0;
        double minLon = -180.0, maxLon = 180.0;
        boolean isEven = true;
        int bit = 0;
        int ch = 0;
        StringBuilder geohash = new StringBuilder();

        while (geohash.length() < precision) {
            if (isEven) {
                double mid = (minLon + maxLon) / 2;
                if (longitude >= mid) {
                    ch |= BITS[bit];
                    minLon = mid;
                } else {
                    maxLon = mid;
                }
            } else {
                double mid = (minLat + maxLat) / 2;
                if (latitude >= mid) {
                    ch |= BITS[bit];
                    minLat = mid;
                } else {
                    maxLat = mid;
                }
            }
            isEven = !isEven;
            if (bit < 4) {
                bit++;
            } else {
                geohash.append(BASE32.charAt(ch));
                bit = 0;
                ch = 0;
            }
        }
        return geohash.toString();
    }

    public static String[] getNeighbourHashes(String geohash) {
        double latErr = latitudeError(geohash.length());
        double lonErr = longitudeError(geohash.length());

        double lat = midpoint(encodeLatitudeLower(geohash), encodeLatitudeUpper(geohash));
        double lon = midpoint(encodeLongitudeLower(geohash), encodeLongitudeUpper(geohash));

        String[] neighbours = new String[4];
        neighbours[0] = encode(lat + latErr, lon - lonErr, geohash.length());
        neighbours[1] = encode(lat + latErr, lon + lonErr, geohash.length());
        neighbours[2] = encode(lat - latErr, lon - lonErr, geohash.length());
        neighbours[3] = encode(lat - latErr, lon + lonErr, geohash.length());
        return neighbours;
    }

    private static double encodeLatitudeLower(String geohash) {
        double minLat = -90.0, maxLat = 90.0;
        boolean isEven = false;
        for (int i = 0; i < geohash.length(); i++) {
            int idx = BASE32.indexOf(geohash.charAt(i));
            for (int j = 0; j < 5; j++) {
                if (!isEven) {
                    double mid = (minLat + maxLat) / 2;
                    if ((idx & BITS[j]) != 0) {
                        minLat = mid;
                    } else {
                        maxLat = mid;
                    }
                }
                isEven = !isEven;
            }
        }
        return minLat;
    }

    private static double encodeLatitudeUpper(String geohash) {
        double minLat = -90.0, maxLat = 90.0;
        boolean isEven = false;
        for (int i = 0; i < geohash.length(); i++) {
            int idx = BASE32.indexOf(geohash.charAt(i));
            for (int j = 0; j < 5; j++) {
                if (!isEven) {
                    double mid = (minLat + maxLat) / 2;
                    if ((idx & BITS[j]) != 0) {
                        minLat = mid;
                    } else {
                        maxLat = mid;
                    }
                }
                isEven = !isEven;
            }
        }
        return maxLat;
    }

    private static double encodeLongitudeLower(String geohash) {
        double minLon = -180.0, maxLon = 180.0;
        boolean isEven = true;
        for (int i = 0; i < geohash.length(); i++) {
            int idx = BASE32.indexOf(geohash.charAt(i));
            for (int j = 0; j < 5; j++) {
                if (isEven) {
                    double mid = (minLon + maxLon) / 2;
                    if ((idx & BITS[j]) != 0) {
                        minLon = mid;
                    } else {
                        maxLon = mid;
                    }
                }
                isEven = !isEven;
            }
        }
        return minLon;
    }

    private static double encodeLongitudeUpper(String geohash) {
        double minLon = -180.0, maxLon = 180.0;
        boolean isEven = true;
        for (int i = 0; i < geohash.length(); i++) {
            int idx = BASE32.indexOf(geohash.charAt(i));
            for (int j = 0; j < 5; j++) {
                if (isEven) {
                    double mid = (minLon + maxLon) / 2;
                    if ((idx & BITS[j]) != 0) {
                        minLon = mid;
                    } else {
                        maxLon = mid;
                    }
                }
                isEven = !isEven;
            }
        }
        return maxLon;
    }

    private static double midpoint(double a, double b) {
        return (a + b) / 2.0;
    }

    private static double latitudeError(int precision) {
        double err = 90.0;
        for (int i = 0; i < precision; i++) {
            err /= (i % 2 == 0) ? 8.0 : 4.0;
        }
        return err;
    }

    private static double longitudeError(int precision) {
        double err = 180.0;
        for (int i = 0; i < precision; i++) {
            err /= (i % 2 == 1) ? 8.0 : 4.0;
        }
        return err;
    }

    public static String[] getAdjacentGrids(String geohash7) {
        String[] neighbours = getNeighbourHashes(geohash7);
        String[] grids = new String[4 + 1];
        grids[0] = geohash7;
        System.arraycopy(neighbours, 0, grids, 1, 4);
        return grids;
    }

    public static double haversineDistance(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }
}
