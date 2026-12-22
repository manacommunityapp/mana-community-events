package com.manacommunity.api.events;

import com.manacommunity.api.events.controller.EventInvoiceController;
import com.manacommunity.api.events.controller.EventPoojaUserRegistrationController;
import com.manacommunity.api.events.dto.AdminPoojaRegistrationRequest;
import com.manacommunity.api.events.entity.EventCulturalEvent;
import com.manacommunity.api.events.entity.EventCulturalRegistration;
import com.manacommunity.api.events.entity.EventInvoice;
import com.manacommunity.api.events.repository.CulturalEventRepository;
import com.manacommunity.api.events.repository.CulturalRegistrationRepository;
import com.manacommunity.api.events.repository.EventCommunityRepository;
import com.manacommunity.api.events.repository.EventInvoiceRepository;
import com.manacommunity.api.events.service.EventInvoiceService;
import com.manacommunity.api.events.service.EventPoojaUserRegistrationService;
import com.manacommunity.api.events.service.impl.CulturalRegistrationServiceImpl;
import com.manacommunity.api.exception.UnauthorizedActionException;
import com.manacommunity.api.user.service.LoggedInUserService;
import com.manacommunity.common.model.Community;
import com.manacommunity.common.user.model.AppUser;
import com.manacommunity.common.user.repository.AppUserRepository;
import com.manacommunity.common.user.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventsTenantIsolationTest {

    @Mock
    private EventInvoiceRepository invoiceRepo;
    @Mock
    private EventCommunityRepository eventRepo;
    @Mock
    private CulturalRegistrationRepository culturalRegRepo;
    @Mock
    private CulturalEventRepository culturalEventRepo;
    @Mock
    private EventPoojaUserRegistrationService poojaService;
    @Mock
    private LoggedInUserService loggedInUserService;
    @Mock
    private AppUserRepository userRepository;

    private AppUser user(Long userId, Long communityId, String role) {
        Community c = Community.builder().id(communityId).build();
        AppUser u = new AppUser();
        u.setId(userId);
        u.setRole(role);
        u.setCommunity(c);
        return u;
    }

    private UserPrincipal principal(AppUser user) {
        return new UserPrincipal(
                user.getId(),
                "user" + user.getId() + "@mana.test",
                "hash",
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())),
                user
        );
    }

    @Test
    void invoiceControllerRejectsCrossCommunityAccess() {
        AppUser adminComm1 = user(1L, 1L, "ADMIN");
        UserPrincipal p1 = principal(adminComm1);
        when(loggedInUserService.resolve(p1)).thenReturn(adminComm1);

        EventInvoiceService invoiceService = new EventInvoiceService(invoiceRepo, eventRepo);
        EventInvoiceController controller = new EventInvoiceController(invoiceService, loggedInUserService);

        Community comm2 = Community.builder().id(2L).build();
        when(invoiceRepo.findById(50L)).thenReturn(Optional.of(EventInvoice.builder().id(50L).community(comm2).build()));

        assertThrows(UnauthorizedActionException.class, () -> controller.delete(50L, p1));
    }

    @Test
    void culturalRegistrationRejectsCrossCommunityAdminAndSpoofedCommunity() {
        CulturalRegistrationServiceImpl service = new CulturalRegistrationServiceImpl(
                culturalRegRepo, culturalEventRepo, eventRepo);

        AppUser adminComm1 = user(2L, 1L, "EVENT_ADMIN");
        when(culturalRegRepo.findById(70L)).thenReturn(Optional.of(
                EventCulturalRegistration.builder().id(70L).communityId(2L).userId(99L).build()));

        assertThrows(UnauthorizedActionException.class, () -> service.getById(70L, adminComm1));
        assertThrows(UnauthorizedActionException.class, () -> service.checkIn(70L, adminComm1));

        EventCulturalEvent eventComm2 = new EventCulturalEvent();
        eventComm2.setId(80L);
        eventComm2.setName("Dance");
        eventComm2.setCommunityId(2L);
        eventComm2.setNeedsRegistration(true);
        when(culturalEventRepo.findById(80L)).thenReturn(Optional.of(eventComm2));
        EventCulturalRegistration req = EventCulturalRegistration.builder().culturalEventId(80L).build();

        assertThrows(UnauthorizedActionException.class, () -> service.createRegistration(req, adminComm1, 2L, false));
    }

    @Test
    void poojaControllerRejectsSpoofedHeaderCommunityId() {
        AppUser adminComm1 = user(3L, 1L, "COMMUNITY_ADMIN");
        UserPrincipal p1 = principal(adminComm1);
        when(loggedInUserService.resolve(p1)).thenReturn(adminComm1);

        EventPoojaUserRegistrationController controller =
                new EventPoojaUserRegistrationController(poojaService, loggedInUserService, userRepository);

        assertThrows(UnauthorizedActionException.class,
                () -> controller.getAllRegistrations(p1, 2L, null));
        assertThrows(UnauthorizedActionException.class,
                () -> controller.adminCreateRegistration(new AdminPoojaRegistrationRequest(), p1, 2L));
    }
}
