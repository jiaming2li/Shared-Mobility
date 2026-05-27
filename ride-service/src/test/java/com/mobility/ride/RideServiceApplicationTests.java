package com.mobility.ride;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(classes = RideServiceApplication.class)
@ActiveProfiles("test")
class RideServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}
