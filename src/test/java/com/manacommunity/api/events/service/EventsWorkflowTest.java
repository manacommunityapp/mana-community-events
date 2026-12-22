package com.manacommunity.api.events.service;

import com.manacommunity.api.events.entity.EventCulturalCategory;
import com.manacommunity.api.events.entity.EventVenue;
import com.manacommunity.api.events.repository.CulturalCategoryRepository;
import com.manacommunity.api.events.repository.EventVenueRepository;
import com.manacommunity.api.events.service.impl.CulturalCategoryServiceImpl;
import com.manacommunity.api.events.service.impl.EventVenueServiceImpl;
import com.manacommunity.api.exception.InvalidInputException;
import com.manacommunity.api.repository.CommunityRepository;
import com.manacommunity.common.exception.ResourceNotFoundException;
import com.manacommunity.common.model.Community;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventsWorkflowTest {

    @Mock
    private CulturalCategoryRepository culturalCategoryRepo;

    @Mock
    private EventVenueRepository venueRepo;

    @Mock
    private CommunityRepository communityRepo;

    private CulturalCategoryServiceImpl culturalCategoryService;
    private EventVenueServiceImpl venueService;

    @BeforeEach
    void setUp() {
        culturalCategoryService = new CulturalCategoryServiceImpl(culturalCategoryRepo);
        venueService = new EventVenueServiceImpl(venueRepo, communityRepo);
    }

    // ── Cultural Category Tests ─────────────────────────────────────────────

    @Test
    void testGetAllCulturalCategoriesSeedsWhenEmpty() {
        when(culturalCategoryRepo.findByCommunityIdOrCommunityIdIsNullOrderByNameAsc(1L))
                .thenReturn(Collections.emptyList())
                .thenReturn(List.of(new EventCulturalCategory(null, "Classical Dance", "Default")));

        when(culturalCategoryRepo.existsByNameIgnoreCase(anyString())).thenReturn(false);

        List<EventCulturalCategory> categories = culturalCategoryService.getAllCulturalCategories(1L);

        assertFalse(categories.isEmpty());
        assertEquals("Classical Dance", categories.get(0).getName());
        verify(culturalCategoryRepo, atLeast(1)).save(any(EventCulturalCategory.class));
    }

    @Test
    void testCreateCulturalCategorySuccess() {
        when(culturalCategoryRepo.findByNameIgnoreCaseAndCommunityId("Theatre", 1L))
                .thenReturn(Optional.empty());

        EventCulturalCategory saved = new EventCulturalCategory(1L, "Theatre", "Drama & Acting");
        when(culturalCategoryRepo.save(any(EventCulturalCategory.class))).thenReturn(saved);

        EventCulturalCategory result = culturalCategoryService.createCulturalCategory(1L, " Theatre ", "Drama & Acting");

        assertNotNull(result);
        assertEquals("Theatre", result.getName());
        assertEquals(1L, result.getCommunityId());
    }

    @Test
    void testCreateCulturalCategoryBlankNameFails() {
        assertThrows(InvalidInputException.class, () ->
                culturalCategoryService.createCulturalCategory(1L, "   ", "Desc"));
        verify(culturalCategoryRepo, never()).save(any());
    }

    @Test
    void testUpdateCulturalCategoryCrossCommunityFails() {
        EventCulturalCategory existing = new EventCulturalCategory(2L, "Music", "Desc");
        when(culturalCategoryRepo.findById(10L)).thenReturn(Optional.of(existing));

        assertThrows(InvalidInputException.class, () ->
                culturalCategoryService.updateCulturalCategory(10L, 1L, "Rock Music", "Desc"));
        verify(culturalCategoryRepo, never()).save(any());
    }

    // ── Event Venue Tests ───────────────────────────────────────────────────

    @Test
    void testGetVenuesByCommunityAndStatus() {
        EventVenue v1 = new EventVenue();
        v1.setName("Grand Clubhouse");
        v1.setStatus("ACTIVE");

        when(venueRepo.findByCommunityIdAndStatusOrderByCreatedAtDesc(1L, "ACTIVE"))
                .thenReturn(List.of(v1));

        List<EventVenue> venues = venueService.getVenues(1L, "ACTIVE");

        assertEquals(1, venues.size());
        assertEquals("Grand Clubhouse", venues.get(0).getName());
    }

    @Test
    void testCreateVenueSuccess() {
        Community comm = new Community();
        comm.setId(1L);
        when(communityRepo.findById(1L)).thenReturn(Optional.of(comm));

        EventVenue input = new EventVenue();
        input.setName("Open Amphitheatre");
        input.setCapacity(500);

        when(venueRepo.save(any(EventVenue.class))).thenAnswer(inv -> inv.getArgument(0));

        EventVenue created = venueService.createVenue(input, 1L);

        assertNotNull(created);
        assertEquals("Open Amphitheatre", created.getName());
        assertEquals("ACTIVE", created.getStatus());
        assertEquals(comm, created.getCommunity());
        assertNotNull(created.getCreatedAt());
    }

    @Test
    void testUpdateVenueDetails() {
        EventVenue existing = new EventVenue();
        existing.setName("Old Hall");
        existing.setCapacity(100);

        when(venueRepo.findById(5L)).thenReturn(Optional.of(existing));
        when(venueRepo.save(any(EventVenue.class))).thenAnswer(inv -> inv.getArgument(0));

        EventVenue updatePayload = new EventVenue();
        updatePayload.setName("Renovated Hall");
        updatePayload.setCapacity(250);

        EventVenue result = venueService.updateVenue(5L, updatePayload);

        assertEquals("Renovated Hall", result.getName());
        assertEquals(250, result.getCapacity());
        assertNotNull(result.getUpdatedAt());
    }

    @Test
    void testDeleteVenue() {
        venueService.deleteVenue(5L);
        verify(venueRepo, times(1)).deleteById(5L);
    }
}
