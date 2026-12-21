package dk.nuuday.smrbo.stock.model.worktasks;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class WorkTask implements Serializable {
    @Schema(description = "Store id for this work task", requiredMode = REQUIRED, example = "7878")
    private Integer storeId;
    @Schema(description = "The type of work task", requiredMode = REQUIRED)
    private WorkTaskType type;
    @Schema(description = "The number of tasks for this store", requiredMode = REQUIRED, example = "2")
    private Long totalTasks;
    @Schema(description = "Timestamp for the oldest task of this type", requiredMode = REQUIRED, example = "2024-03-01 24:32:33")
    private LocalDateTime oldestTask;
}
