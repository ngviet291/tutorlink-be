package org.group3.tutorlink.features.tracking.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.group3.tutorlink.features.tracking.repo.UserEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventCleanupScheduler {

    private final UserEventRepository userEventRepository;

    @Value("${tracking.events.retention-days:90}")
    private long retentionDays;

    @Scheduled(cron = "${tracking.events.cleanup-cron:0 0 3 * * *}", zone = "${tracking.events.cleanup-zone:Asia/Bangkok}")
    @Transactional
    public void deleteExpiredEvents() {
        Instant cutoff = Instant.now().minus(retentionDays, ChronoUnit.DAYS);
        int deleted = userEventRepository.deleteReceivedBefore(cutoff);
        if (deleted > 0) {
            log.info("Deleted {} tracking events received before {} (retention: {} days)",
                    deleted, cutoff, retentionDays);
        }
    }
}
