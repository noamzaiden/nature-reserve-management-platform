package com.noam.reserve.events;

// Per-reserve event totals computed by the database
public interface ReserveEventCounts {

    Long getReserveId();

    Long getTotalEvents();

    Long getOpenEvents();
}
