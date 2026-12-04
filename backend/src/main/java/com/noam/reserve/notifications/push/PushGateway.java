package com.noam.reserve.notifications.push;

// Delivers notifications to devices. The default only logs; a Firebase Cloud Messaging
// implementation can replace it without changing any code that creates notifications.
public interface PushGateway {

    void send(PushMessage message);
}
