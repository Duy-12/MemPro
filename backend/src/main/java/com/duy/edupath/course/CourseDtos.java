package com.duy.edupath.course;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CourseDtos {

    private CourseDtos() {
    }

    public record CreateCourseRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 50) String courseCode,
            String description) {
    }

    public record UpdateCourseRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 50) String courseCode,
            String description) {
    }

    public record CourseSummaryResponse(
            UUID id,
            String title,
            String courseCode,
            String description,
            boolean isPublic,
            Instant createdAt,
            int unitCount,
            int nodeCount,
            int completedNodeCount,
            int crackedNodeCount) {
    }

    public record SkillTreeResponse(
            UUID courseId,
            String title,
            String courseCode,
            String description,
            List<UnitTreeDto> units) {
    }

    public record UnitTreeDto(
            UUID id,
            String title,
            String description,
            int orderIndex,
            List<LessonNodeTreeDto> nodes) {
    }

    public record LessonNodeTreeDto(
            UUID id,
            UUID unitId,
            UUID prerequisiteNodeId,
            String title,
            String summaryMarkdown,
            int orderIndex,
            boolean isBossNode,
            String status,
            int masteryLevel,
            boolean isCracked,
            Instant nextReviewAt,
            int questionCount) {
    }

    public record ReorderSkillTreeRequest(
            @NotEmpty List<@Valid UnitOrderItem> units) {
    }

    public record UnitOrderItem(
            @NotNull UUID unitId,
            @NotNull List<@NotNull UUID> nodeIds) {
    }
}
