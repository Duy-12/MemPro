package com.duy.edupath.course;

import java.util.List;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UnitRepository extends JpaRepository<Unit, UUID> {

    List<Unit> findAllByCourseIdOrderByOrderIndex(UUID courseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select unit from Unit unit where unit.id = :unitId")
    java.util.Optional<Unit> findByIdForUpdate(@Param("unitId") UUID unitId);
}
