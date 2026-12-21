package dk.nuuday.smrbo.stock.controllers;

import dk.nuuday.smrbo.stock.entities.EanOverride;
import dk.nuuday.smrbo.stock.repositories.EanOverrideRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "EanOverride")
@RequestMapping(path = {"/v1/ean-override"})
@Slf4j
@RequiredArgsConstructor
public class EanOverrideController {

    private final EanOverrideRepository eanOverrideRepository;

    @GetMapping(path = "/{ean}", produces = "application/json")
    @Operation(summary = "get EAN override", operationId = "getEanOverride")
    public ResponseEntity<EanOverride> getEanOverride(@Parameter(example = "5707241101491", required = true)
                                                      @PathVariable final String ean) {

        log.info("getEanOverride called with ean {}", ean);
        var eanOverride = eanOverrideRepository.findByEan(ean);
        log.info("getEanOverride found eanOverride {}", eanOverride.orElse(null));

        return eanOverride.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping(path = "/{ean}", produces = "application/json")
    @Operation(summary = "get EAN override", operationId = "deleteEanOverride")
    public ResponseEntity<EanOverride> deleteEanOverride(@Parameter(example = "5707241101491", required = true)
                                                         @PathVariable final String ean) {

        log.info("deleteEanOverride called with ean {}", ean);
        var eanOverride = eanOverrideRepository.findByEan(ean);
        eanOverride.ifPresent(eanOverrideRepository::delete);
        log.info("deleteEanOverride found eanOverride {}", eanOverride.orElse(null));

        return eanOverride.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping(path = "/{ean}/{itemNumber}", produces = "application/json")
    @Operation(summary = "get EAN override", operationId = "createEanOverride")
    public ResponseEntity<EanOverride> createEanOverride(@Parameter(example = "5707241101491", required = true)
                                                         @PathVariable final String ean,
                                                         @Parameter(example = "12345678", required = true)
                                                         @PathVariable final String itemNumber) {

        log.info("createEanOverride called with ean {}, itemNumber {}", ean, itemNumber);
        var eanOverrideOptional = eanOverrideRepository.findByEan(ean);
        if (eanOverrideOptional.isPresent()) {
            log.info("createEanOverride found eanOverride {}", eanOverrideOptional.get());
            return ResponseEntity.badRequest().build();
        }

        final var eanOverride = eanOverrideRepository.save(EanOverride.builder()
            .ean(ean)
            .itemNumber(itemNumber)
            .build());

        return ResponseEntity.ok(eanOverride);
    }
}
