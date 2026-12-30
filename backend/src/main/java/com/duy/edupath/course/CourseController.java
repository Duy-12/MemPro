package com.duy.edupath.course;

import com.duy.edupath.course.CourseDtos.CourseSummaryResponse;
import com.duy.edupath.course.CourseDtos.CreateCourseRequest;
import com.duy.edupath.course.CourseDtos.ReorderSkillTreeRequest;
import com.duy.edupath.course.CourseDtos.SkillTreeResponse;
import com.duy.edupath.course.CourseDtos.UpdateCourseRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping
    public List<CourseSummaryResponse> list(Authentication authentication) {
        return courseService.listCourses(authentication.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseSummaryResponse create(
            Authentication authentication,
            @Valid @RequestBody CreateCourseRequest request) {
        return courseService.createCourse(authentication.getName(), request);
    }

    @PutMapping("/{courseId}")
    public CourseSummaryResponse update(
            Authentication authentication,
            @PathVariable UUID courseId,
            @Valid @RequestBody UpdateCourseRequest request) {
        return courseService.updateCourse(authentication.getName(), courseId, request);
    }

    @DeleteMapping("/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication authentication, @PathVariable UUID courseId) {
        courseService.deleteCourse(authentication.getName(), courseId);
    }

    @GetMapping("/{courseId}/skill-tree")
    public SkillTreeResponse skillTree(Authentication authentication, @PathVariable UUID courseId) {
        return courseService.getSkillTree(authentication.getName(), courseId);
    }

    @PatchMapping("/{courseId}/skill-tree/reorder")
    public SkillTreeResponse reorder(
            Authentication authentication,
            @PathVariable UUID courseId,
            @Valid @RequestBody ReorderSkillTreeRequest request) {
        return courseService.reorderSkillTree(authentication.getName(), courseId, request);
    }
}
