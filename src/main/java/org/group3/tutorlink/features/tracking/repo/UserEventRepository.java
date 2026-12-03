package org.group3.tutorlink.features.tracking.repo;

import org.group3.tutorlink.features.tracking.entity.UserEvent;
import org.group3.tutorlink.features.tracking.enums.ClientEventType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface UserEventRepository extends JpaRepository<UserEvent, UUID> {
    @Modifying
    @Query("delete from UserEvent e where e.receivedAt < :cutoff")
    int deleteReceivedBefore(@Param("cutoff") Instant cutoff);

    List<UserEvent> findByUserIdAndNameInAndOccurredAtAfterOrderByOccurredAtDesc(
            UUID userId, Collection<ClientEventType> names, Instant occurredAt, Pageable pageable);
}
