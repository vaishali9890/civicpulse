package com.civicpulse.service;

import com.civicpulse.kafka.Topics;
import com.civicpulse.model.Complaint;
import com.civicpulse.repo.ComplaintRepository;
import com.civicpulse.security.AuthUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.*;

@Service
public class ComplaintService {
    private static final Logger log = LoggerFactory.getLogger(ComplaintService.class);
    private static final String STATS_KEY = "stats:v1";
    static final Set<String> STATUSES = Set.of("OPEN", "IN_PROGRESS", "RESOLVED", "REJECTED");
    static final Set<String> PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH");
    private static final double DUPLICATE_RADIUS_M = 100;
    private static final double DUPLICATE_THRESHOLD = 0.30;
    private static final Map<String, String> IMAGE_TYPES =
            Map.of("image/jpeg", ".jpg", "image/png", ".png", "image/webp", ".webp");

    private final ComplaintRepository repo;
    private final JdbcTemplate jdbc;
    private final StringRedisTemplate redis;
    private final KafkaTemplate<String, String> kafka;
    private final SimpMessagingTemplate ws;
    private final ObjectMapper mapper;
    private final String uploadDir;

    public ComplaintService(ComplaintRepository repo, JdbcTemplate jdbc, StringRedisTemplate redis,
                            KafkaTemplate<String, String> kafka, SimpMessagingTemplate ws, ObjectMapper mapper,
                            @Value("${app.upload-dir}") String uploadDir) {
        this.repo = repo; this.jdbc = jdbc; this.redis = redis; this.kafka = kafka; this.ws = ws; this.mapper = mapper;
        this.uploadDir = uploadDir;
    }

    public List<Complaint> list() { return repo.findAllByOrderByCreatedAtDesc(); }

    public List<Complaint> nearby(double lat, double lng, double radius) { return repo.findNearby(lat, lng, radius); }

    public Complaint get(Long id) {
        return repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Complaint not found"));
    }

    public Complaint create(String title, String description, double lat, double lng, AuthUser user) {
        Complaint c = new Complaint();
        c.setTitle(title); c.setDescription(description); c.setLat(lat); c.setLng(lng);
        c.setReporterId(user.id());
        c.setDuplicateOf(findDuplicate(title + " " + description, lat, lng));
        c = repo.save(c);                       // PostgreSQL = source of truth
        audit(c.getId(), user.id(), "CREATED", null);
        publishCreated(c);                      // async AI classification via Kafka
        broadcast("CREATED", c);
        evictStats();
        return c;
    }

    /** Possible duplicate = open complaint within 100 m whose text is similar enough. Only a flag; admin decides. */
    private Long findDuplicate(String text, double lat, double lng) {
        Long best = null;
        double bestScore = 0;
        for (Complaint other : repo.findNearby(lat, lng, DUPLICATE_RADIUS_M)) {
            if ("RESOLVED".equals(other.getStatus()) || "REJECTED".equals(other.getStatus())) continue;
            double score = TextSimilarity.jaccard(text, other.getTitle() + " " + other.getDescription());
            if (score >= DUPLICATE_THRESHOLD && score > bestScore) {
                best = other.getId();
                bestScore = score;
            }
        }
        return best;
    }

    /** Only the reporter or staff can attach a photo; only JPEG/PNG/WebP, max 5 MB (see application.yml). */
    public Complaint attachPhoto(Long id, MultipartFile file, AuthUser user) {
        Complaint c = get(id);
        boolean staff = "ADMIN".equals(user.role()) || "WORKER".equals(user.role());
        if (!staff && !Objects.equals(c.getReporterId(), user.id()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the reporter or staff can add a photo");
        String ext = IMAGE_TYPES.get(file.getContentType());
        if (ext == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only JPEG, PNG or WebP images are allowed");
        try {
            Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            String name = UUID.randomUUID() + ext;     // random name: no path traversal, no overwrites
            file.transferTo(dir.resolve(name));
            c.setPhotoPath(name);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not save the photo");
        }
        c = repo.save(c);
        audit(id, user.id(), "PHOTO_ADDED", c.getPhotoPath());
        broadcast("UPDATED", c);
        return c;
    }

    /** Workers and admins update progress on the ground. */
    public Complaint updateStatus(Long id, String status, AuthUser user) {
        requireIn(STATUSES, status, "status");
        Complaint c = get(id);
        String old = c.getStatus();
        c.setStatus(status);
        c = repo.save(c);
        audit(id, user.id(), "STATUS_CHANGED", old + " -> " + status);
        broadcast("UPDATED", c);
        evictStats();
        return c;
    }

    /** Final administrative decision, made by an authorized human (AI only suggests). */
    public Complaint decide(Long id, String category, String priority, String status, AuthUser user) {
        Complaint c = get(id);
        if (category != null && !category.isBlank()) c.setCategory(category);
        if (priority != null) { requireIn(PRIORITIES, priority, "priority"); c.setPriority(priority); }
        if (status != null) { requireIn(STATUSES, status, "status"); c.setStatus(status); }
        c = repo.save(c);
        audit(id, user.id(), "ADMIN_DECISION", "category=" + c.getCategory() + ", priority=" + c.getPriority() + ", status=" + c.getStatus());
        broadcast("UPDATED", c);
        evictStats();
        return c;
    }

    public void applyAiResult(Long id, String category, String priority, double confidence) {
        Complaint c = get(id);
        c.setAiCategory(category); c.setAiPriority(priority); c.setAiConfidence(confidence);
        repo.save(c);
        audit(id, null, "AI_SUGGESTION", category + "/" + priority + " (" + confidence + ")");
        broadcast("UPDATED", c);
    }

    /** Redis cache-aside (30s TTL). If Redis is down we fall back to PostgreSQL. */
    public Map<String, Object> stats() {
        try {
            String cached = redis.opsForValue().get(STATS_KEY);
            if (cached != null) return mapper.readValue(cached, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("Redis read failed, using database: {}", e.getMessage());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("byStatus", group("status"));
        out.put("byCategory", group("category"));
        out.put("total", jdbc.queryForObject("SELECT COUNT(*) FROM complaints", Long.class));
        try {
            redis.opsForValue().set(STATS_KEY, mapper.writeValueAsString(out), Duration.ofSeconds(30));
        } catch (Exception e) {
            log.warn("Redis write failed: {}", e.getMessage());
        }
        return out;
    }

    private Map<String, Long> group(String column) {
        Map<String, Long> m = new LinkedHashMap<>();
        jdbc.query("SELECT " + column + " AS k, COUNT(*) AS n FROM complaints GROUP BY " + column,
                rs -> { m.put(rs.getString("k"), rs.getLong("n")); });
        return m;
    }

    private void evictStats() {
        try { redis.delete(STATS_KEY); } catch (Exception e) { log.warn("Redis evict failed: {}", e.getMessage()); }
    }

    private void audit(Long complaintId, Long actorId, String action, String detail) {
        jdbc.update("INSERT INTO audit_log (complaint_id, actor_id, action, detail) VALUES (?,?,?,?)",
                complaintId, actorId, action, detail);
    }

    private void publishCreated(Complaint c) {
        try {
            String json = mapper.writeValueAsString(Map.of(
                    "id", c.getId(), "title", c.getTitle(), "description", c.getDescription(),
                    "lat", c.getLat(), "lng", c.getLng()));
            kafka.send(Topics.CREATED, String.valueOf(c.getId()), json);
        } catch (JsonProcessingException e) {
            log.error("Could not serialize event for complaint {}", c.getId(), e);
        }
    }

    private void broadcast(String type, Complaint c) {
        ws.convertAndSend("/topic/complaints", Map.of("type", type, "complaint", c));
    }

    private void requireIn(Set<String> allowed, String value, String field) {
        if (!allowed.contains(value))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + field + ": " + value);
    }
}
