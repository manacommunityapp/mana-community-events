package com.manacommunity.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
        "com.manacommunity.api",
        "com.manacommunity.common.security",
        "com.manacommunity.common.outbox",
        "com.manacommunity.common.notification"
})
@EntityScan(
        basePackages = {
                "com.manacommunity.api",
                "com.manacommunity.common.user.model",
                "com.manacommunity.common.outbox"
        },
        basePackageClasses = {
                com.manacommunity.common.model.AuditLog.class,
                com.manacommunity.common.model.Community.class,
                com.manacommunity.common.model.CommunityModule.class,
                com.manacommunity.common.model.Contact.class,
                com.manacommunity.common.model.Role.class,
                com.manacommunity.common.model.RolePermission.class
        }
)
@EnableJpaRepositories(basePackages = {
        "com.manacommunity.api",
        "com.manacommunity.common.repository",
        "com.manacommunity.common.user.repository",
        "com.manacommunity.common.outbox"
})
public class EventsApplication {

    public static void main(String[] args) {
        SpringApplication.run(EventsApplication.class, args);
    }
}
