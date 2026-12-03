package org.group3.tutorlink.features.tracking.service;

import lombok.RequiredArgsConstructor;
import org.group3.tutorlink.features.tracking.entity.UserEvent;
import org.group3.tutorlink.features.tracking.enums.ClientEventType;
import org.group3.tutorlink.features.tracking.repo.UserEventRepository;
import org.group3.tutorlink.features.user.repository.TutorRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Derives a student's subject interests from recently viewed or favorited tutors. */
@Service
@RequiredArgsConstructor
public class StudentTrackingInterestService {

    private static final int MAX_EVENTS = 500;
    private static final int LOOKBACK_DAYS = 90;
    private static final List<ClientEventType> INTEREST_EVENTS = List.of(
            ClientEventType.TUTOR_PROFILE_VIEWED,
            ClientEventType.TUTOR_FAVORITED);

    private final UserEventRepository userEventRepository;
    private final TutorRepository tutorRepository;

    public Set<UUID> subjectIdsFor(UUID studentId) {
        List<UserEvent> events = userEventRepository
                .findByUserIdAndNameInAndOccurredAtAfterOrderByOccurredAtDesc(
                        studentId,
                        INTEREST_EVENTS,
                        Instant.now().minus(LOOKBACK_DAYS, ChronoUnit.DAYS),
                        PageRequest.of(0, MAX_EVENTS));

        Set<UUID> tutorIds = events.stream()
                .map(UserEvent::getProps)
                .filter(props -> props != null)
                .map(StudentTrackingInterestService::tutorIdFrom)
                .flatMap(java.util.Optional::stream)
                .collect(Collectors.toSet());

        if (tutorIds.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(tutorRepository.findSubjectIdsByTutorIds(tutorIds));
    }

    private static java.util.Optional<UUID> tutorIdFrom(Map<String, Object> props) {
        Object value = props.containsKey("tutorId") ? props.get("tutorId") : props.get("tutor_id");
        if (value == null) {
            return java.util.Optional.empty();
        }
        try {
            return java.util.Optional.of(UUID.fromString(value.toString()));
        } catch (IllegalArgumentException ignored) {
            return java.util.Optional.empty();
        }
    }
}
