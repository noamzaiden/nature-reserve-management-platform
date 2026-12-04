package com.noam.reserve.events;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EventRepository extends JpaRepository<Event, Long> {
    @EntityGraph(attributePaths = {"reserve", "assignedUser", "media"})
    List<Event> findByReserveId(Long reserveId);

    @EntityGraph(attributePaths = {"reserve", "assignedUser", "media"})
    List<Event> findByReserveManagerId(Long managerId);

    @EntityGraph(attributePaths = {"reserve", "assignedUser", "media"})
    List<Event> findByReserveIdAndPublishedToTravelersTrueAndStatusNot(Long reserveId, EventStatus status);

    @Override
    @EntityGraph(attributePaths = {"reserve", "assignedUser", "media"})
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
}
