package org.group3.tutorlink.features.user.repository;

import org.group3.tutorlink.features.user.entity.Tutor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import org.group3.tutorlink.features.user.enums.VerificationStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;

public interface TutorRepository extends JpaRepository<Tutor, UUID> {

    @Query("SELECT DISTINCT s.id FROM Tutor t JOIN t.subjects s WHERE t.id IN :tutorIds")
    List<UUID> findSubjectIdsByTutorIds(@Param("tutorIds") Collection<UUID> tutorIds);

    @Query("""
            SELECT t FROM Tutor t
            WHERE t.verificationStatus = :status
              AND t.userStatus = org.group3.tutorlink.features.user.enums.UserStatus.ACTIVE
              AND (CAST(:name AS string) IS NULL OR
                   LOWER(t.fullName) LIKE
                   LOWER(CONCAT('%', CAST(:name AS string), '%')))
              AND (
                  CAST(:subjectName AS string) IS NULL
                  OR EXISTS (
                      SELECT 1
                      FROM Tutor tutor
                      JOIN tutor.subjects subject
                      WHERE tutor.id = t.id
                        AND LOWER(subject.name) LIKE
                            LOWER(CONCAT('%', CAST(:subjectName AS string), '%'))
                  )
              )
            
              AND (CAST(:province AS string) IS NULL OR
                   LOWER(t.address.province) LIKE
                   LOWER(CONCAT('%', CAST(:province AS string), '%')))
            
              AND (:minRate IS NULL OR t.hourlyRate >= :minRate)
              AND (:maxRate IS NULL OR t.hourlyRate <= :maxRate)
              AND (:minRating IS NULL OR t.averageRating >= :minRating)
              AND (:minExperience IS NULL OR t.experienceYears >= :minExperience)
              AND (:cursor IS NULL OR t.id < :cursor)
            
            ORDER BY t.id DESC
            """)
    List<Tutor> findApprovedTutors(
            @Param("status") VerificationStatus status,
            @Param("name") String name,
            @Param("subjectName") String subjectName,
            @Param("province") String province,
            @Param("minRate") Double minRate,
            @Param("maxRate") Double maxRate,
            @Param("minRating") Double minRating,
            @Param("minExperience") Integer minExperience,
            @Param("cursor") UUID cursor,
            Pageable pageable
    );


    @Query("""
                SELECT CASE WHEN COUNT(s) > 0 THEN true ELSE false END
                FROM Tutor t
                JOIN t.subjects s
                WHERE t.id = :tutorId
                  AND s.id = :subjectId
            """)
    boolean existsSubject(
            @Param("tutorId") UUID tutorId,
            @Param("subjectId") UUID subjectId
    );


    // BayesianRating
    @Query("""
            SELECT t FROM Tutor t
            LEFT JOIN Review r ON r.tutor = t
            WHERE t.verificationStatus = org.group3.tutorlink.features.user.enums.VerificationStatus.APPROVED
              AND t.userStatus = org.group3.tutorlink.features.user.enums.UserStatus.ACTIVE
            GROUP BY t
            ORDER BY (COUNT(r) * t.averageRating + 5 * 4.0) / (COUNT(r) + 5) DESC,
                     t.experienceYears DESC, t.id DESC
            """)
    List<Tutor> findTopTutorN(Pageable pageable);
}
