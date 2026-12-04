package com.noam.reserve.notifications.push;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

// Used until a real push provider is configured; apps read their inbox by polling meanwhile
@Component
public class LoggingPushGateway implements PushGateway {

    private static final Logger log = LoggerFactory.getLogger(LoggingPushGateway.class);

    @Override
    public void send(PushMessage message) {
        log.debug("Push to user {}: {} - {}", message.recipientUserId(), message.type(), message.title());
    }
}
