package com.noam.reserve.reserves.mapper;

import com.noam.reserve.reserves.Area;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.dto.AreaDto;
import com.noam.reserve.reserves.dto.ReserveResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ReserveMapper {

    @Mapping(source = "manager.id", target = "managerUserId")
    ReserveResponseDto toResponseDto(Reserve reserve);

    AreaDto toAreaDto(Area area);

    Area toAreaEntity(AreaDto dto);
}
