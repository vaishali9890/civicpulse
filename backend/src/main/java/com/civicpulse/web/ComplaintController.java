package com.civicpulse.web;

import com.civicpulse.model.Complaint;
import com.civicpulse.security.AuthUser;
import com.civicpulse.service.ComplaintService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {
    public record CreateRequest(@NotBlank @Size(max = 150) String title, @NotBlank String description,
                                @NotNull Double lat, @NotNull Double lng) {}
    public record StatusRequest(@NotBlank String status) {}
    public record DecisionRequest(String category, String priority, String status) {}

    private final ComplaintService service;

    public ComplaintController(ComplaintService service) { this.service = service; }

    @GetMapping
    public List<Complaint> list() { return service.list(); }

    @GetMapping("/nearby")
    public List<Complaint> nearby(@RequestParam double lat, @RequestParam double lng,
                                  @RequestParam(defaultValue = "1000") double radius) {
        return service.nearby(lat, lng, radius);
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() { return service.stats(); }

    @GetMapping("/{id}")
    public Complaint get(@PathVariable Long id) { return service.get(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Complaint create(@Valid @RequestBody CreateRequest r, @AuthenticationPrincipal AuthUser user) {
        return service.create(r.title(), r.description(), r.lat(), r.lng(), user);
    }

    @PostMapping(path = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Complaint photo(@PathVariable Long id, @RequestParam("file") MultipartFile file,
                           @AuthenticationPrincipal AuthUser user) {
        return service.attachPhoto(id, file, user);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('WORKER','ADMIN')")
    public Complaint status(@PathVariable Long id, @Valid @RequestBody StatusRequest r, @AuthenticationPrincipal AuthUser user) {
        return service.updateStatus(id, r.status(), user);
    }

    @PatchMapping("/{id}/decision")
    @PreAuthorize("hasRole('ADMIN')")
    public Complaint decision(@PathVariable Long id, @RequestBody DecisionRequest r, @AuthenticationPrincipal AuthUser user) {
        return service.decide(id, r.category(), r.priority(), r.status(), user);
    }
}
