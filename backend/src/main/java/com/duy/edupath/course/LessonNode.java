package com.duy.edupath.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "lesson_nodes", uniqueConstraints = @UniqueConstraint(columnNames = {"unit_id", "order_index"}))
@Getter
@Setter
@NoArgsConstructor
public class LessonNode {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "unit_id", nullable = false)
    private UUID unitId;

    @Column(name = "prerequisite_node_id")
    private UUID prerequisiteNodeId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "summary_markdown", nullable = false)
    private String summaryMarkdown;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Column(name = "is_boss_node", nullable = false)
    private boolean isBossNode;
}
