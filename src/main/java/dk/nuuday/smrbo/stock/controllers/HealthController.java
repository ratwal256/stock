package dk.nuuday.smrbo.stock.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.actuate.health.HealthComponent;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@Tag(name = "Health")
@RequestMapping(path = {"/v1/health"})
@RequiredArgsConstructor
public class HealthController {
    private final HealthEndpoint healthEndpoint;

    @GetMapping(produces = "application/json")
    @Operation(summary = "Get health information", operationId = "getHealth")
    public HealthComponent getHealth() {
        return healthEndpoint.health();
    }
}
