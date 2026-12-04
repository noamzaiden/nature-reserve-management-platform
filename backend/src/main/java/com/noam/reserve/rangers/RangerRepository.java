package com.noam.reserve.rangers;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RangerRepository extends JpaRepository<Ranger, Long> {

    @EntityGraph(attributePaths = {"reserve", "user"})
    List<Ranger> findByReserveManagerIdOrderByFullNameAsc(Long managerId);

    @EntityGraph(attributePaths = {"reserve", "user"})
    List<Ranger> findByReserveIdInOrderByFullNameAsc(Collection<Long> reserveIds);

    @EntityGraph(attributePaths = {"reserve", "user"})
    Optional<Ranger> findWithReserveById(Long id);

    boolean existsByReserveIdAndPhone(Long reserveId, String phone);

    boolean existsByReserveIdAndPhoneAndIdNot(Long reserveId, String phone, Long id);

    boolean existsByReserveId(Long reserveId);

    @EntityGraph(attributePaths = {"reserve", "user"})
    Optional<Ranger> findByUserId(Long userId);

    // written at most once a minute per ranger, however often the app polls
    @Modifying
    @Query("update Ranger r set r.lastSeenAt = :now where r.user.id = :userId and (r.lastSeenAt is null or r.lastSeenAt < :threshold)")
    int touchLastSeen(@Param("userId") Long userId, @Param("now") Instant now, @Param("threshold") Instant threshold);
}
