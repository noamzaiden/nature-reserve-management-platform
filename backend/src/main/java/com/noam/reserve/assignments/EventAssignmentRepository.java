package com.noam.reserve.assignments;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EventAssignmentRepository extends JpaRepository<EventAssignment, Long> {

    @EntityGraph(attributePaths = {"event", "event.reserve", "ranger", "ranger.user"})
    Optional<EventAssignment> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"event", "event.reserve", "ranger"})
    Optional<EventAssignment> findFirstByRangerIdAndStatusIn(Long rangerId, Collection<AssignmentStatus> statuses);

    @EntityGraph(attributePaths = {"event", "ranger"})
    List<EventAssignment> findByRangerIdInAndStatusInOrderByOfferedAtDesc(Collection<Long> rangerIds,
                                                                          Collection<AssignmentStatus> statuses);

    @EntityGraph(attributePaths = {"event", "event.reserve"})
    List<EventAssignment> findTop30ByRangerIdOrderByOfferedAtDesc(Long rangerId);

    @EntityGraph(attributePaths = {"event", "ranger", "ranger.user"})
    List<EventAssignment> findByStatusAndOfferedAtBefore(AssignmentStatus status, Instant cutoff);

    boolean existsByRangerIdAndStatusIn(Long rangerId, Collection<AssignmentStatus> statuses);

    // before a ranger is removed: events lose the link, then the ranger's assignments go
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE events SET current_assignment_id = NULL
            WHERE current_assignment_id IN (SELECT id FROM event_assignments WHERE ranger_id = :rangerId)
            """, nativeQuery = true)
    int detachEventsFromRanger(@Param("rangerId") Long rangerId);
}
