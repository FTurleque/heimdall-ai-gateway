package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;

class DeliberateDefectTest {

    @Test
    void failsOnPurpose() {
        fail("deliberate defect");
    }
}
