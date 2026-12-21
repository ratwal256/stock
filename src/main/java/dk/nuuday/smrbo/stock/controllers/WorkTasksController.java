package dk.nuuday.smrbo.stock.controllers;

import dk.nuuday.smrbo.stock.model.worktasks.PendingWorkTasksResponse;
import dk.nuuday.smrbo.stock.services.WorkTasksService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "WorkTasks")
@RequestMapping(path = {"/v1/work-tasks"})
@Slf4j
@RequiredArgsConstructor
public class WorkTasksController {
    private final WorkTasksService workTasksService;

    @GetMapping(path = "/{storeId}", produces = "application/json")
    @Operation(summary = "List pending work tasks for a store", operationId = "getPendingWorkTasks")
    public ResponseEntity<PendingWorkTasksResponse> getPendingWorkTasks(@Parameter(example = "7878", required = true)
                                                                        @PathVariable final Integer storeId) {

        log.info(">>> getPendingWorkTasks storeId {}", storeId);

        return ResponseEntity.ok(workTasksService.getPendingWorkTasks(storeId));
    }

}
