package com.manacommunity.api.events.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs the notification queries for real; the other tests mock the repositories. */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:events;MODE=PostgreSQL;INIT=CREATE SCHEMA IF NOT EXISTS manacommunity",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class EventNotificationQueriesTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan({"com.manacommunity.api.events", "com.manacommunity.common.model", "com.manacommunity.common.user.model"})
    @EnableJpaRepositories(basePackageClasses = EventScheduledNotificationRepository.class,
            includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
                    EventBookingRegistrationRepository.class, EventScheduledNotificationRepository.class}),
            excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
                    pattern = ".*repository\\.(?!EventBookingRegistrationRepository|EventScheduledNotificationRepository).*"))
    static class EventEntitiesOnly {
    }

    @Autowired private EventBookingRegistrationRepository bookings;
    @Autowired private EventScheduledNotificationRepository notifications;

    @Test
    void theyRun() {
        assertThat(bookings.findActiveRegistrantUserIds(1L)).isEmpty();
        assertThat(notifications.findWithEvent(1L)).isEmpty();
        assertThat(notifications.transition(1L, List.of("scheduled"), "paused", LocalDateTime.now())).isZero();
    }
}
