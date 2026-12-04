package com.noam.reserve.events;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface EventRepository extends JpaRepository<Event, Long> {
    @EntityGraph(attributePaths = {"reserve", "currentAssignment", "currentAssignment.ranger", "media"})
    List<Event> findByReserveId(Long reserveId);

    // open events plus events closed recently, so old history does not slow down every refresh
    @EntityGraph(attributePaths = {"reserve", "currentAssignment", "currentAssignment.ranger", "media"})
    @Query("""
            select e from Event e
            where e.reserve.manager.id = :managerId
              and (e.status <> :closedStatus or e.closedAt >= :closedSince)
            order by e.createdAt desc, e.id desc
            """)
    List<Event> findRecentForManager(@Param("managerId") Long managerId,
                                     @Param("closedStatus") EventStatus closedStatus,
                                     @Param("closedSince") Instant closedSince);

    @EntityGraph(attributePaths = {"reserve", "currentAssignment", "currentAssignment.ranger", "media"})
    List<Event> findByReserveIdAndPublishedToTravelersTrueAndStatusNot(Long reserveId, EventStatus status);

    @Override
    @EntityGraph(attributePaths = {"reserve", "currentAssignment", "currentAssignment.ranger", "media"})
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

    // published events closed recently, so travelers see that the problem was handled
    @Query("""
            select e from Event e
            where e.reserve.manager is not null
              and e.publishedToTravelers = true
              and e.status = :closedStatus
              and e.closedAt >= :closedSince
            order by e.closedAt desc, e.id desc
            """)
    List<Event> findRecentlyResolvedForTravelers(@Param("closedStatus") EventStatus closedStatus,
                                                 @Param("closedSince") Instant closedSince);

    List<Event> findByTrackingTokenIn(Collection<String> trackingTokens);
}
