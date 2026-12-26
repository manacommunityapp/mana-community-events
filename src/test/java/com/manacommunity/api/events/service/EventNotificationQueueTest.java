package com.manacommunity.api.events.service;

import com.manacommunity.api.events.dto.ScheduleNotificationRequest;
import com.manacommunity.api.events.entity.EventCommunity;
import com.manacommunity.api.events.entity.EventScheduledNotification;
import com.manacommunity.api.events.repository.EventBookingRegistrationRepository;
import com.manacommunity.api.events.repository.EventCommunityRepository;
import com.manacommunity.api.events.repository.EventScheduledNotificationRepository;
import com.manacommunity.common.exception.InvalidInputException;
import com.manacommunity.common.exception.ResourceNotFoundException;
import com.manacommunity.common.model.Community;
import com.manacommunity.common.user.model.AppUser;
import com.manacommunity.common.user.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** This service only queues event notifications, so it must never call one sent. */
class EventNotificationQueueTest {

    private final EventScheduledNotificationRepository repo = mock(EventScheduledNotificationRepository.class);
    private final EventCommunityRepository eventRepo = mock(EventCommunityRepository.class);
    private final EventBookingRegistrationRepository bookings = mock(EventBookingRegistrationRepository.class);
    private final AppUserRepository users = mock(AppUserRepository.class);
    private final EventScheduledNotificationService service = new EventScheduledNotificationService(
            repo, eventRepo, new EventNotificationRecipients(bookings, users));

    private final LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
    private EventCommunity event;
    private AppUser admin;

    @BeforeEach
    void setUp() {
        Community society = Community.builder().id(1L).build();
        event = EventCommunity.builder().id(7L).title("Diwali Mela").community(society).build();
        admin = new AppUser();
        admin.setId(5L);
        admin.setRole("COMMUNITY_ADMIN");
        admin.setCommunity(society);
        AppUser member = new AppUser();
        member.setId(20L);
        when(eventRepo.findByIdAndCommunity_Id(7L, 1L)).thenReturn(Optional.of(event));
        when(repo.save(any())).thenAnswer(call -> call.getArgument(0));
        when(bookings.findActiveRegistrantUserIds(7L)).thenReturn(List.of(11L, 12L));
        when(users.findByCommunityIdAndIsActiveTrue(1L)).thenReturn(List.of(member));
    }

    private static ScheduleNotificationRequest request(boolean sendNow, boolean sendToAll, List<Long> ids, String at) {
        ScheduleNotificationRequest request = new ScheduleNotificationRequest();
        request.setChannels(List.of("email", "inApp"));
        request.setSendNow(sendNow);
        request.setSendToAll(sendToAll);
        request.setRecipientIds(ids);
        request.setScheduledAt(at);
        return request;
    }

    @Test
    void sendNowIsQueuedAsDueNowWithTheRealNumberOfPeople() {
        service.schedule(7L, request(true, true, null, null), admin);

        ArgumentCaptor<EventScheduledNotification> saved = ArgumentCaptor.forClass(EventScheduledNotification.class);
        verify(repo).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo("scheduled");
        assertThat(saved.getValue().getSentAt()).isNull();
        assertThat(saved.getValue().getRecipientsCount()).isEqualTo(2);
        assertThat(saved.getValue().getScheduledAt()).isCloseTo(now, within(1, java.time.temporal.ChronoUnit.MINUTES));
    }

    @Test
    void anEventWithoutRegistrationsHasNoRecipients() {
        when(bookings.findActiveRegistrantUserIds(7L)).thenReturn(List.of());
        assertThat(service.schedule(7L, request(true, true, null, null), admin).getRecipients()).isZero();
    }

    @Test
    void chosenPeopleMustBeRegisteredOrInTheSociety() {
        assertThat(service.schedule(7L, request(true, false, List.of(11L, 20L, 99L), null), admin).getRecipients())
                .isEqualTo(2);
        assertThatThrownBy(() -> service.schedule(7L, request(true, false, List.of(99L), null), admin))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void aMissingUnreadableOrPastTimeIsRefused() {
        for (String time : new String[] {null, "tomorrow", now.minusHours(3).toString()}) {
            assertThatThrownBy(() -> service.schedule(7L, request(false, true, null, time), admin))
                    .isInstanceOf(InvalidInputException.class);
        }
        verify(repo, never()).save(any());
    }

    @Test
    void anotherSocietysEventIsNotFound() {
        assertThatThrownBy(() -> service.schedule(8L, request(true, true, null, null), admin))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.cancelAll(8L, admin)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void resendQueuesItAgainAndASentOneCannotBeCancelled() {
        EventScheduledNotification sent = EventScheduledNotification.builder().id(1L).event(event).status("sent").build();
        when(repo.findById(1L)).thenReturn(Optional.of(sent));

        assertThatThrownBy(() -> service.cancel(7L, 1L, admin)).isInstanceOf(IllegalStateException.class);
        assertThat(service.resend(7L, 1L, admin).getStatus()).isEqualTo("scheduled");
        assertThatThrownBy(() -> service.resend(7L, 1L, admin)).isInstanceOf(IllegalStateException.class);
    }
}
