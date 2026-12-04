package com.noam.reserve.events.mapper;

import com.noam.reserve.events.Event;
import com.noam.reserve.events.EventMedia;
import com.noam.reserve.events.dto.EventRequestDto;
import com.noam.reserve.events.dto.EventMediaDto;
import com.noam.reserve.events.dto.EventResponseDto;
import com.noam.reserve.events.dto.PublicEventDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface EventMapper {

    @Mapping(source = "reserve.id", target = "reserveId")
    @Mapping(source = "reserve.name", target = "reserveName")
    @Mapping(source = "assignedRanger.id", target = "assignedRangerId")
    @Mapping(source = "assignedRanger.fullName", target = "assignedRangerName")
    EventResponseDto toDto(Event event);

    EventMediaDto toMediaDto(EventMedia media);

    @Mapping(source = "reserve.id", target = "reserveId")
    PublicEventDto toPublicDto(Event event);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "closedAt", ignore = true)
    @Mapping(target = "reserve", ignore = true)
    @Mapping(target = "assignedRanger", ignore = true)
    @Mapping(target = "media", ignore = true)
    @Mapping(target = "origin", ignore = true)
    @Mapping(target = "reporterName", ignore = true)
    Event toEntity(EventRequestDto dto);
}
