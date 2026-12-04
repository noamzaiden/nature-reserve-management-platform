package com.noam.reserve.notifications.dto;

import java.util.List;

// No ids means every notification
public class MarkNotificationsReadDto {

    private List<Long> ids;

    public List<Long> getIds() { return ids; }
    public void setIds(List<Long> ids) { this.ids = ids; }
}
