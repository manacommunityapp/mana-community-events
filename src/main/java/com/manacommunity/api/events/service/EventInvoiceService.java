package com.manacommunity.api.events.service;

import com.manacommunity.api.events.dto.EventInvoiceRequest;
import com.manacommunity.api.events.dto.EventInvoiceResponse;
import com.manacommunity.api.events.entity.EventCommunity;
import com.manacommunity.api.events.entity.EventInvoice;
import com.manacommunity.api.events.repository.EventCommunityRepository;
import com.manacommunity.api.events.repository.EventInvoiceRepository;
import com.manacommunity.api.events.security.EventTenantSupport;
import com.manacommunity.common.exception.ResourceNotFoundException;
import com.manacommunity.common.model.Community;
import com.manacommunity.common.user.model.AppUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EventInvoiceService {

    private final EventInvoiceRepository invoiceRepo;
    private final EventCommunityRepository eventRepo;

    @Transactional(readOnly = true)
    public List<EventInvoiceResponse> getByEvent(Long eventId) {
        return getByEvent(eventId, null);
    }

    @Transactional(readOnly = true)
    public List<EventInvoiceResponse> getByEvent(Long eventId, Long callerCommunityId) {
        if (callerCommunityId != null) {
            EventCommunity event = eventRepo.findById(eventId)
                    .orElseThrow(() -> new ResourceNotFoundException("Event", eventId));
            Long evCommunityId = event.getCommunity() != null ? event.getCommunity().getId() : null;
            EventTenantSupport.verifySameCommunity(callerCommunityId, evCommunityId, "Event");
        }
        return invoiceRepo.findByEventIdOrderByCreatedAtDesc(eventId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<EventInvoiceResponse> getByCommunity(Long communityId) {
        return invoiceRepo.findByCommunityIdOrderByCreatedAtDesc(communityId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional
    public EventInvoiceResponse create(EventInvoiceRequest req, AppUser user, Community community) {
        EventCommunity event = eventRepo.findById(req.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException("Event", req.getEventId()));
        if (!EventTenantSupport.isSuperAdmin(user) && community != null) {
            Long evCommunityId = event.getCommunity() != null ? event.getCommunity().getId() : null;
            EventTenantSupport.verifySameCommunity(community.getId(), evCommunityId, "Event");
        }

        BigDecimal amount = req.getAmount() != null ? req.getAmount() : BigDecimal.ZERO;
        BigDecimal tax = req.getTaxAmount() != null ? req.getTaxAmount() : BigDecimal.ZERO;
        BigDecimal total = req.getTotalAmount() != null ? req.getTotalAmount() : amount.add(tax);

        EventInvoice invoice = EventInvoice.builder()
                .event(event)
                .community(community)
                .createdBy(user)
                .invoiceNumber(req.getInvoiceNumber())
                .vendorName(req.getVendorName())
                .invoiceDate(parseDate(req.getInvoiceDate()))
                .dueDate(parseDate(req.getDueDate()))
                .amount(amount)
                .taxAmount(tax)
                .totalAmount(total)
                .category(req.getCategory() != null ? req.getCategory() : "OTHER")
                .status(req.getStatus() != null ? req.getStatus() : "PENDING")
                .invoiceUrl(req.getInvoiceUrl())
                .fileId(req.getFileId())
                .notes(req.getNotes())
                .build();

        return toResponse(invoiceRepo.save(invoice));
    }

    @Transactional
    public EventInvoiceResponse update(Long id, EventInvoiceRequest req) {
        return update(id, req, null);
    }

    @Transactional
    public EventInvoiceResponse update(Long id, EventInvoiceRequest req, Long callerCommunityId) {
        EventInvoice inv = invoiceRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", id));
        Long invCommunityId = inv.getCommunity() != null ? inv.getCommunity().getId() : null;
        EventTenantSupport.verifySameCommunity(callerCommunityId, invCommunityId, "EventInvoice");

        BigDecimal amount = req.getAmount() != null ? req.getAmount() : inv.getAmount();
        BigDecimal tax = req.getTaxAmount() != null ? req.getTaxAmount() : inv.getTaxAmount();
        BigDecimal total = req.getTotalAmount() != null ? req.getTotalAmount() : amount.add(tax);

        inv.setInvoiceNumber(req.getInvoiceNumber());
        inv.setVendorName(req.getVendorName());
        inv.setInvoiceDate(parseDate(req.getInvoiceDate()));
        inv.setDueDate(parseDate(req.getDueDate()));
        inv.setAmount(amount);
        inv.setTaxAmount(tax);
        inv.setTotalAmount(total);
        inv.setCategory(req.getCategory() != null ? req.getCategory() : inv.getCategory());
        inv.setStatus(req.getStatus() != null ? req.getStatus() : inv.getStatus());
        inv.setInvoiceUrl(req.getInvoiceUrl());
        inv.setFileId(req.getFileId());
        inv.setNotes(req.getNotes());

        return toResponse(invoiceRepo.save(inv));
    }

    @Transactional
    public EventInvoiceResponse updateStatus(Long id, String status) {
        return updateStatus(id, status, null);
    }

    @Transactional
    public EventInvoiceResponse updateStatus(Long id, String status, Long callerCommunityId) {
        EventInvoice inv = invoiceRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", id));
        Long invCommunityId = inv.getCommunity() != null ? inv.getCommunity().getId() : null;
        EventTenantSupport.verifySameCommunity(callerCommunityId, invCommunityId, "EventInvoice");
        inv.setStatus(status);
        return toResponse(invoiceRepo.save(inv));
    }

    @Transactional
    public void delete(Long id) {
        delete(id, null);
    }

    @Transactional
    public void delete(Long id, Long callerCommunityId) {
        EventInvoice inv = invoiceRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", id));
        Long invCommunityId = inv.getCommunity() != null ? inv.getCommunity().getId() : null;
        EventTenantSupport.verifySameCommunity(callerCommunityId, invCommunityId, "EventInvoice");
        invoiceRepo.delete(inv);
    }

    private EventInvoiceResponse toResponse(EventInvoice inv) {
        DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
        return EventInvoiceResponse.builder()
                .id(inv.getId())
                .eventId(inv.getEvent().getId())
                .eventTitle(inv.getEvent().getTitle())
                .invoiceNumber(inv.getInvoiceNumber())
                .vendorName(inv.getVendorName())
                .invoiceDate(inv.getInvoiceDate() != null ? inv.getInvoiceDate().toString() : null)
                .dueDate(inv.getDueDate() != null ? inv.getDueDate().toString() : null)
                .amount(inv.getAmount())
                .taxAmount(inv.getTaxAmount())
                .totalAmount(inv.getTotalAmount())
                .category(inv.getCategory())
                .status(inv.getStatus())
                .invoiceUrl(inv.getInvoiceUrl())
                .fileId(inv.getFileId())
                .notes(inv.getNotes())
                .createdByName(inv.getCreatedBy() != null ? inv.getCreatedBy().getFullName() : null)
                .createdAt(inv.getCreatedAt() != null ? inv.getCreatedAt().format(fmt) : null)
                .updatedAt(inv.getUpdatedAt() != null ? inv.getUpdatedAt().format(fmt) : null)
                .build();
    }

    private LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        return LocalDate.parse(s);
    }
}
