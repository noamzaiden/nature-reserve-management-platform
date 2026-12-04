package com.reserve.mobile;

import java.util.Collections;
import java.util.List;

// One snapshot of everything the app shows: reserves, alerts, recently handled alerts, and places
final class TravelerFeed {

    private final List<Reserve> reserves;
    private final List<Event> events;
    private final List<Event> resolvedEvents;
    private final List<Poi> pois;
    private final long fetchedAtMillis;

    TravelerFeed(List<Reserve> reserves, List<Event> events, List<Event> resolvedEvents, List<Poi> pois, long fetchedAtMillis) {
        this.reserves = Collections.unmodifiableList(reserves);
        this.events = Collections.unmodifiableList(events);
        this.resolvedEvents = Collections.unmodifiableList(resolvedEvents);
        this.pois = Collections.unmodifiableList(pois);
        this.fetchedAtMillis = fetchedAtMillis;
    }

    List<Reserve> getReserves() {
        return reserves;
    }

    List<Event> getEvents() {
        return events;
    }

    // alerts closed in the last day, so travelers see that reports get handled
    List<Event> getResolvedEvents() {
        return resolvedEvents;
    }

    List<Poi> getPois() {
        return pois;
    }

    long getFetchedAtMillis() {
        return fetchedAtMillis;
    }
}
