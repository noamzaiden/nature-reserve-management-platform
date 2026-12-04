package com.noam.reserve.reserves;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ReservePoiRepository extends JpaRepository<ReservePoi, Long> {
    List<ReservePoi> findByReserveIdOrderByNameAsc(Long reserveId);
    Optional<ReservePoi> findByIdAndReserveId(Long id, Long reserveId);
    boolean existsByTypeId(Long typeId);

    // every public POI in one query, with its type loaded
    @Query("""
            select p from ReservePoi p
            join fetch p.type
            where p.reserve.manager is not null
            order by p.reserve.id, p.name
            """)
    List<ReservePoi> findAllForActiveReserves();
}
