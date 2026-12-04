package com.noam.reserve.rangers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RangerStatusChangeRepository extends JpaRepository<RangerStatusChange, Long> {

    List<RangerStatusChange> findByRangerIdOrderByChangedAtDescIdDesc(Long rangerId);
}
