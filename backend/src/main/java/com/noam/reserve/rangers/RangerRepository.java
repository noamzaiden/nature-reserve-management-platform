package com.noam.reserve.rangers;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
