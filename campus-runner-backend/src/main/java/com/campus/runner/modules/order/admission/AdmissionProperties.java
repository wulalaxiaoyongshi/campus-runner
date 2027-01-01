package com.campus.runner.modules.order.admission;

import jakarta.validation.constraints.*;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Independent switches. Values are per JVM. Zero disables an individual flow rule. */
@Data
@Validated
@ConfigurationProperties("campus.accept")
public class AdmissionProperties {
    private boolean lock;
    private boolean sentinel;
    private boolean semaphore;
    private boolean breaker = true;
    @Min(0) private int qps = 100;
    @Min(0) private int inflight = 64;
    @Min(0) private int userRate = 2;
    @Min(0) private int orderRate;
    @Min(1) @Max(19) private int permits = 8;
    // Both zero preserves the original fail-fast path.
    @Min(0) @Max(92) private int maxWaiters;
    @Min(0) @Max(10000) private int waitMs;
    @AssertTrue(message = "enable waiting with both a capacity and a deadline on a bounded semaphore")
    public boolean isWaitSafe() {
        return (maxWaiters == 0 && waitMs == 0)
                || (semaphore && maxWaiters > 0 && waitMs > 0 && (!lock || leaseMs > waitMs + 3 * timeoutMs));
    }
    @Min(50) @Max(3000) private int timeoutMs = 600;
    @Min(1000) @Max(120000) private int leaseMs = 30000;
    @Min(10) private int slowMs = 300;
    @AssertTrue(message = "lock lease too short for the configured timeout")
    public boolean isLeaseSafe() { return leaseMs > 2 * timeoutMs; }
}
