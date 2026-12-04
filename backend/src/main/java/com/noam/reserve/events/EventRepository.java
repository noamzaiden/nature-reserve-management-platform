package com.noam.reserve.events;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface EventRepository extends JpaRepository<Event, Long> {
    @EntityGraph(attributePaths = {"reserve", "assignedRanger", "media"})
    List<Event> findByReserveId(Long reserveId);

    // open events plus events closed recently, so old history does not slow down every refresh
    @EntityGraph(attributePaths = {"reserve", "assignedRanger", "media"})
    @Query("""
            select e from Event e
            where e.reserve.manager.id = :managerId
              and (e.status <> :closedStatus or e.closedAt >= :closedSince)
            order by e.createdAt desc, e.id desc
            """)
    List<Event> findRecentForManager(@Param("managerId") Long managerId,
                                     @Param("closedStatus") EventStatus closedStatus,
                                     @Param("closedSince") Instant closedSince);

    @EntityGraph(attributePaths = {"reserve", "assignedRanger", "media"})
    List<Event> findByReserveIdAndPublishedToTravelersTrueAndStatusNot(Long reserveId, EventStatus status);

    @Override
    @EntityGraph(attributePaths = {"reserve", "assignedRanger", "media"})
    Optional<Event> findById(Long id);

    // one query for the whole traveler feed instead of one per reserve
    @Query("""
            select e from Event e
            where e.reserve.manager is not null
              and e.publishedToTravelers = true
              and e.status <> :closedStatus
            order by e.createdAt desc, e.id desc
            """)
    List<Event> findPublishedOpenForActiveReserves(@Param("closedStatus") EventStatus closedStatus);

    @Query("""
            select e.reserve.id as reserveId,
                   count(e) as totalEvents,
                   sum(case when e.status <> :closedStatus then 1 else 0 end) as openEvents
            from Event e
            group by e.reserve.id
            """)
    List<ReserveEventCounts> countEventsByReserve(@Param("closedStatus") EventStatus closedStatus);

    // the open events of many rangers in one query
    List<Event> findByAssignedRangerIdInAndStatusNotOrderByCreatedAtDesc(Collection<Long> rangerIds, EventStatus status);

    boolean existsByAssignedRangerIdAndStatusNot(Long rangerId, EventStatus status);

    boolean existsByAssignedRangerIdAndStatusNotAndIdNot(Long rangerId, EventStatus status, Long eventId);

    // before a ranger is removed, the closed events they handled keep their history but lose the link
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Event e set e.assignedRanger = null where e.assignedRanger.id = :rangerId")
    int clearAssignedRanger(@Param("rangerId") Long rangerId);
}
