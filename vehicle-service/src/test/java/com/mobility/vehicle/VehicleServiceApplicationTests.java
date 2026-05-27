package com.mobility.vehicle;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(classes = VehicleServiceApplication.class)
@ActiveProfiles("test")
class VehicleServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}
