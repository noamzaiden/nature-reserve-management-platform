package com.noam.reserve.events;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventLogRepository extends JpaRepository<EventLog, Long> {

    @EntityGraph(attributePaths = "performedBy")
    List<EventLog> findByEventIdOrderByCreatedAtDescIdDesc(Long eventId);
}
