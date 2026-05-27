# Distributed Shared Mobility Platform — Architecture Specification

## 1. Project Overview

**Project Name:** SharedMobility Platform
**Type:** Distributed Microservices SaaS (Course Project, Team of 4)
**Tech Stack:** Java 17, Spring Boot 3.x, Spring Cloud, Kubernetes-ready
**Infrastructure:** Eureka (Service Registry), Spring Cloud Gateway (API Gateway), Kafka (Async Messaging), Redis (GeoHash / Cache), MySQL (Persistence), gRPC (Internal IPC), OpenFeign (Service-to-Service HTTP)

---

## 2. Architecture Overview

```
┌─────────────────────────────────────────────────────────────────┐
│                        External Clients                          │
│                    (Mobile App / Web Client)                    │
└─────────────────────────────┬───────────────────────────────────┘
                              │ HTTPS / REST
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                    Spring Cloud Gateway                         │
│                 (Authentication, Rate Limiting,                 │
│                  Routing, Load Balancing)                        │
└─────────────────────────────┬───────────────────────────────────┘
                              │ Internal HTTP / gRPC
          ┌───────────────────┼───────────────────┐
          │                   │                   │
          ▼                   ▼                   ▼
┌─────────────────┐ ┌─────────────────┐ ┌─────────────────┐
│   User Service  │ │ Vehicle Service  │ │ Location Service │
│  Port: 8081     │ │   Port: 8082     │ │    Port: 8083   │
│  MySQL + Redis  │ │  MySQL + Redis   │ │  Redis GeoHash   │
└────────┬────────┘ └────────┬────────┘ └────────┬────────┘
         │                   │                   │
         │   ┌───────────────┴───────────────┐   │
         │   │         Kafka Topic           │   │
         │   │   (vehicle-location-updates)  │───┘
         │   └───────────────────────────────┘
         │                   │                   │
         ▼                   ▼                   ▼
┌─────────────────┐ ┌─────────────────┐ ┌─────────────────┐
│  Ride Service   │ │ Payment Service │ │ Service Registry │
│   Port: 8084    │ │   Port: 8085    │ │  (Eureka 8761)   │
│  MySQL + Redis  │ │  MySQL + Redis  │ │                  │
└─────────────────┘ └─────────────────┘ └─────────────────┘

Internal Communication:
  - REST via OpenFeign (fallback, synchronous)
  - gRPC (primary, enforced contracts for critical paths)
  - Kafka (async event streaming for location updates)
```

---

## 3. Service Catalog

### 3.1 Service Registry (Eureka Server)
- **Port:** 8761
- **Purpose:** Central service registry for all microservices
- **Key Features:** Service registration, discovery, health monitoring

### 3.2 API Gateway
- **Port:** 9000
- **Purpose:** Single entry point, routing, auth, rate limiting
- **Routes:**
  - `/api/users/**` → User Service (8081)
  - `/api/vehicles/**` → Vehicle Service (8082)
  - `/api/locations/**` → Location Service (8083)
  - `/api/rides/**` → Ride Service (8084)
  - `/api/payments/**` → Payment Service (8085)

### 3.3 User Service
- **Port:** 8081
- **DB:** MySQL + Redis (JWT token cache)
- **Entities:** User (id, username, email, password, role, phone, created_at)
- **Features:** Registration, Login (JWT), Profile management, Auth token management

### 3.4 Vehicle Service
- **Port:** 8082
- **DB:** MySQL + Redis (vehicle status cache)
- **Entities:** Vehicle (id, type, plate_number, status, battery_level, last_location_id)
- **Features:** CRUD, status management, near-by vehicle discovery via gRPC call to Location Service

### 3.5 Location Service ⭐ (Core Innovation)
- **Port:** 8083
- **Storage:** Redis (GeoHash precision-7 grids)
- **Entities:** VehicleLocation (vehicle_id, lat, lon, timestamp, geohash_grid)
- **Key Features:**
  - **GeoHash Precision-7 Grid Indexing:** Each grid cell ≈ 153m × 153m
  - **Overlapping Grid Regions:** Each vehicle registered in 4 adjacent grids (eliminate boundary-miss)
  - **Nearest Vehicle Query:** < 30ms P99 latency via GEORADIUS
  - **GPS Ingestion Pipeline:** Kafka consumer batch-updates Redis GeoHash index
  - **Load Testing Target:** 50K vehicles @ 30s interval = ~1,667 updates/second

### 3.6 Ride Service
- **Port:** 8084
- **DB:** MySQL + Redis
- **Entities:** Ride (id, user_id, vehicle_id, pickup_location, dropoff_location, status, started_at, ended_at, distance_km, fare_amount)
- **Features:** Ride lifecycle (REQUESTED → ACTIVE → COMPLETED/CANCELLED), distance calculation, fare estimation

### 3.7 Payment Service
- **Port:** 8085
- **DB:** MySQL + Redis
- **Entities:** Payment (id, ride_id, user_id, amount, method, status, transaction_id)
- **Features:** Payment processing, idempotency, refund support

### 3.8 common-lib
- **Purpose:** Shared DTOs, exceptions, utilities, gRPC proto definitions
- **Used by:** All microservices

### 3.9 grpc-contracts
- **Purpose:** Generated gRPC stub code from .proto definitions
- **Protocol:** Protocol Buffers v3

---

## 4. GeoHash Implementation Details

### 4.1 Precision-7 Grid
- Each cell: ~153m × 153m at equator
- Format: 7-character base32 string (e.g., `9q8pbcru`)
- Redis key pattern: `geo:grid:{geohash7}`

### 4.2 Overlapping Grid Strategy
Each vehicle location stored in **4 adjacent grids** (center + 3 neighbors):
```
    [G1]
[G0] [GC] [G2]
    [G3]
```
This guarantees that boundary queries never miss vehicles whose true nearest neighbor
falls across a grid boundary.

### 4.3 Nearest Vehicle Query Algorithm
```
1. Compute GeoHash of query point (precision-7)
2. Query Redis GEORADIUS on grid GC
3. Merge results from 4 adjacent grids
4. Calculate Haversine distance for each candidate
5. Sort and return top-N nearest vehicles
6. Deduplicate by vehicle_id
```

---

## 5. Kafka GPS Ingestion Pipeline

### 5.1 Topic: `vehicle-location-updates`
- Partitions: 12 (for parallelism)
- Key: vehicle_id
- Message Schema (JSON):
```json
{
  "vehicleId": "string",
  "latitude": "double",
  "longitude": "double",
  "timestamp": "ISO-8601",
  "speed": "double",
  "heading": "double",
  "batteryLevel": "double"
}
```

### 5.2 Location Service Consumer
- Batch consumption: 100 messages per poll
- Async processing with configurable thread pool
- Atomic Redis update (MULTI/EXEC transaction)
- Dead Letter Queue (DLQ) for failed messages

---

## 6. API Contracts (REST)

### User Service
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /api/users/register | Register new user |
| POST | /api/users/login | Authenticate |
| GET | /api/users/{id} | Get user profile |
| PUT | /api/users/{id} | Update profile |

### Vehicle Service
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /api/vehicles | Register vehicle |
| GET | /api/vehicles/{id} | Get vehicle |
| PUT | /api/vehicles/{id}/status | Update status |
| GET | /api/vehicles/nearby | Find nearby vehicles |

### Location Service
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /api/locations/update | Update vehicle location |
| GET | /api/locations/vehicle/{id} | Get current location |
| GET | /api/locations/nearby | Geo-query nearby |

### Ride Service
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /api/rides/request | Request a ride |
| POST | /api/rides/{id}/start | Start ride |
| POST | /api/rides/{id}/complete | Complete ride |
| POST | /api/rides/{id}/cancel | Cancel ride |
| GET | /api/rides/{id} | Get ride details |

### Payment Service
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /api/payments/process | Process payment |
| GET | /api/payments/{id} | Get payment status |
| POST | /api/payments/{id}/refund | Refund payment |

---

## 7. gRPC Internal Contracts

### 7.1 LocationService (gRPC)
```protobuf
service LocationService {
  rpc GetVehicleLocation(GetLocationRequest) returns (LocationResponse);
  rpc GetNearbyVehicles(NearbyRequest) returns (NearbyResponse);
  rpc StreamLocationUpdates(StreamRequest) returns (stream LocationResponse);
}
```

### 7.2 VehicleService (gRPC)
```protobuf
service VehicleService {
  rpc GetVehicle(GetVehicleRequest) returns (VehicleResponse);
  rpc UpdateVehicleStatus(UpdateStatusRequest) returns (VehicleResponse);
}
```

---

## 8. Database Schema

### MySQL Databases (one per service)
- `user_db` — users table
- `vehicle_db` — vehicles table
- `ride_db` — rides table
- `payment_db` — payments table

### Redis Keys
- `geo:vehicles:{vehicleId}` — Single vehicle geo entry (GEOADD)
- `geo:grid:{geohash7}` — Grid membership set
- `vehicle:status:{vehicleId}` — Cached status
- `user:session:{userId}` — Session data

---

## 9. Performance Targets

| Metric | Target |
|--------|--------|
| Nearest vehicle query P99 | < 30ms |
| GPS E2E latency (IoT → Redis) P99 | < 20ms |
| Throughput (vehicles @ 30s interval) | 50,000 |
| gRPC call P99 | < 10ms |
| API Gateway P99 | < 50ms |

---

## 10. Project Structure

```
SharedMobility/
├── pom.xml                          # Parent POM
├── docker-compose.yml               # Infrastructure
├── config/
│   ├── application.yml              # Shared config
│   └── services/
│       ├── user-service.yml
│       ├── vehicle-service.yml
│       ├── location-service.yml
│       ├── ride-service.yml
│       └── payment-service.yml
├── common-lib/
│   ├── pom.xml
│   └── src/main/java/com/mobility/common/
├── grpc-contracts/
│   ├── pom.xml
│   ├── src/main/proto/
│   └── target/generated-sources/
├── service-registry/
│   └── src/main/java/com/mobility/registry/
├── api-gateway/
│   └── src/main/java/com/mobility/gateway/
├── user-service/
│   └── src/main/java/com/mobility/user/
├── vehicle-service/
│   └── src/main/java/com/mobility/vehicle/
├── location-service/
│   └── src/main/java/com/mobility/location/
├── ride-service/
│   └── src/main/java/com/mobility/ride/
└── payment-service/
    └── src/main/java/com/mobility/payment/
```

---

## 11. Acceptance Criteria

- [ ] All 8 modules compile without errors
- [ ] Docker Compose starts all infrastructure (Kafka, Redis, MySQL)
- [ ] Eureka dashboard accessible at localhost:8761
- [ ] Gateway routes requests to all services
- [ ] GeoHash precision-7 storage and query working
- [ ] Kafka consumer processes location messages
- [ ] gRPC stubs generated and usable
- [ ] Unit tests cover core business logic in each service
- [ ] README documents how to run the project
