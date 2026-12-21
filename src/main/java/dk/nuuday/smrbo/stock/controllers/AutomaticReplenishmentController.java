package dk.nuuday.smrbo.stock.controllers;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentDetails;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentUpdate;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentUpdateResponse;
import dk.nuuday.smrbo.stock.model.replenisment.MinimumStockLevel;
import dk.nuuday.smrbo.stock.model.replenisment.MinimumStockLevelsResponse;
import dk.nuuday.smrbo.stock.services.AutomaticReplenishmentService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

@RestController
@Slf4j
@Tag(name = "AutomaticReplenishment")
@RequestMapping(path = {"/v1/automatic-replenishment"})
@RequiredArgsConstructor
public class AutomaticReplenishmentController {

    private final AutomaticReplenishmentService automaticReplenishmentService;
    private final Tracer tracer;

    @GetMapping(path = "{itemNumber}", produces = "application/json")
    @Operation(summary = "Get automatic replenishment configuration for itemNumber", operationId = "getAutomaticReplenishment")
    public ResponseEntity<AutomaticReplenishmentDetails> getAutomaticReplenishment(@Parameter(description = "The itemNumber to get configuration for", example = "601403", required = true)
                                                                                   @PathVariable("itemNumber") final String itemNumber) {

        Optional<AutomaticReplenishmentDetails> response = automaticReplenishmentService.getAutomaticReplenishmentDetails(itemNumber);

        return response.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping(path = "{itemNumber}", produces = "application/json")
    @Operation(summary = "Get automatic replenishment configuration for itemNumber", operationId = "updateAutomaticReplenishment")
    public ResponseEntity<AutomaticReplenishmentUpdateResponse> updateAutomaticReplenishment(@Parameter(description = "The itemNumber to get configuration for", example = "601403", required = true)
                                                                                             @PathVariable("itemNumber") final String itemNumber,
                                                                                             @Parameter(description = "Updated data for the configuration", required = true)
                                                                                             @RequestBody final AutomaticReplenishmentUpdate automaticReplenishment) throws InputErrorException, InternalErrorException {

        AutomaticReplenishmentDetails updatedDetails = automaticReplenishmentService.updateAutomaticReplenishmentDetails(itemNumber, automaticReplenishment);

        return ResponseEntity.ok(AutomaticReplenishmentUpdateResponse.builder()
            .result(Result.SUCCESS)
            .message("Automatic replenishment updated")
            .trackingId(getTrackingId())
            .automaticReplenishment(updatedDetails)
            .build());
    }

    @GetMapping(produces = "application/json")
    @Operation(summary = "Get automatic replenishment configuration for itemNumber", operationId = "getMinimumStockLevels")
    public ResponseEntity<MinimumStockLevelsResponse> getMinimumStockLevels(@Parameter(description = "List of storeIds to load the configuration for", required = true)
                                                                            @RequestParam("storeIds") final List<Integer> storeIds,
                                                                            @Parameter(description = "List of itemNumbers to load the configuration for", required = true)
                                                                            @RequestParam("itemNumbers") final List<String> itemNumbers) {

        List<MinimumStockLevel> minimumStockLevels = automaticReplenishmentService.getMinimumStockLevels(storeIds, itemNumbers);
        return ResponseEntity.ok(MinimumStockLevelsResponse.builder()
            .result(Result.SUCCESS)
            .message("Returning minimum stock levels")
            .trackingId(getTrackingId())
            .minimumStockLevels(minimumStockLevels)
            .build());
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }

}
