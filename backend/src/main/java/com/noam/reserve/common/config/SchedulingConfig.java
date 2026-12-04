package com.noam.reserve.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// Background jobs, such as expiring assignment offers nobody answered
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
