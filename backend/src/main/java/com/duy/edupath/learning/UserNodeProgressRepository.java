package com.duy.edupath.learning;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserNodeProgressRepository extends JpaRepository<UserNodeProgress, UUID> {

    Optional<UserNodeProgress> findByUserIdAndNodeId(UUID userId, UUID nodeId);

    List<UserNodeProgress> findAllByUserId(UUID userId);
}
