package com.noam.reserve.common.web;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

// Adds ETags to the public read endpoints so polling clients get 304 responses when nothing changed
@Configuration
public class HttpCachingConfig {

    @Bean
    public FilterRegistrationBean<ShallowEtagHeaderFilter> publicEtagFilter() {
        FilterRegistrationBean<ShallowEtagHeaderFilter> registration = new FilterRegistrationBean<>(new ShallowEtagHeaderFilter());
        registration.addUrlPatterns(
                "/api/public/feed",
                "/api/public/reserves",
                "/api/public/events",
                "/api/public/reserves/*",
                "/api/ranger/me"
        );
        registration.setName("publicEtagFilter");
        return registration;
    }
}
