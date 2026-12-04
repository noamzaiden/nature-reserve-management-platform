package com.noam.reserve.events;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventLogRepository extends JpaRepository<EventLog, Long> {

    List<EventLog> findByEventIdOrderByCreatedAtDescIdDesc(Long eventId);
}
