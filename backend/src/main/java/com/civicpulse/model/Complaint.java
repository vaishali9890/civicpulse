package com.civicpulse.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "complaints")
@Getter @Setter
public class Complaint {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    @Column(columnDefinition = "TEXT")
    private String description;
    private String category = "UNCLASSIFIED";
    private String priority = "MEDIUM";
    private String status = "OPEN";
    private double lat;
    private double lng;
    @JsonIgnore
    private Long reporterId;
    // AI output is only a recommendation; admins decide the final category/priority.
    private String aiCategory;
    private String aiPriority;
    private Double aiConfidence;
    // Set automatically when a similar open complaint exists within ~100 m. Admin decides what to do.
    private Long duplicateOf;
    // File name of the uploaded photo (served at /uploads/<name>)
    private String photoPath;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void touch() { updatedAt = Instant.now(); }
}
