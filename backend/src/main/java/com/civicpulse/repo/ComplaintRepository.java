package com.civicpulse.repo;

import com.civicpulse.model.Complaint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    List<Complaint> findAllByOrderByCreatedAtDesc();

    /** PostGIS: complaints within radius (meters) of a point, using the GiST index. */
    @Query(nativeQuery = true, value = """
        SELECT * FROM complaints
        WHERE ST_DWithin(geom, CAST(ST_SetSRID(ST_MakePoint(:lng, :lat), 4326) AS geography), :radius)
        ORDER BY created_at DESC
        """)
    List<Complaint> findNearby(@Param("lat") double lat, @Param("lng") double lng, @Param("radius") double radius);
}
