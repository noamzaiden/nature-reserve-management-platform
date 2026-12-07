package com.noam.reserve.reserves;

import com.noam.reserve.reserves.dto.ReserveResponseDto;
import com.noam.reserve.reserves.dto.ReserveSuggestionDto;
import com.noam.reserve.reserves.mapper.ReserveMapper;
import com.noam.reserve.security.CurrentUserService;
import com.noam.reserve.users.User;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ReserveService {

    private final ReserveRepository reserveRepository;
    private final ReserveMapper reserveMapper;
    private final CurrentUserService currentUserService;

    public ReserveService(
            ReserveRepository reserveRepository,
            ReserveMapper reserveMapper,
            CurrentUserService currentUserService
    ) {
        this.reserveRepository = reserveRepository;
        this.reserveMapper = reserveMapper;
        this.currentUserService = currentUserService;
    }

    public List<ReserveResponseDto> getAllReserves() {
        User currentUser = currentUserService.getRequiredManager();
        return reserveRepository.findByManagerId(currentUser.getId())
                .stream()
                .map(reserveMapper::toResponseDto)
                .toList();
    }

    public List<ReserveSuggestionDto> getInactiveReserveSuggestions() {
        currentUserService.getRequiredManager();
        return reserveRepository.findByManagerIsNullOrderByNameAsc().stream()
                .map(reserve -> new ReserveSuggestionDto(
                        reserve.getId(),
                        reserve.getName(),
                        reserve.getDisplayName() == null ? reserve.getName() : reserve.getDisplayName(),
                        reserve.getRegion()
                ))
                .toList();
    }

    public List<ReserveResponseDto> getPublicReserves() {
        return reserveRepository.findByManagerIsNotNullOrderByNameAsc().stream()
                .map(reserveMapper::toResponseDto)
                .toList();
    }
}
