package com.noam.reserve.rangers;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Every ranger status change goes through here, so the status log is always complete
@Service
public class RangerStatusService {

    private final RangerStatusChangeRepository statusChangeRepository;

    public RangerStatusService(RangerStatusChangeRepository statusChangeRepository) {
        this.statusChangeRepository = statusChangeRepository;
    }

    @Transactional
    public void change(Ranger ranger, RangerStatus status, StatusSource source) {
        RangerStatus previous = ranger.getStatus();
        if (ranger.changeStatus(status, source)) {
            statusChangeRepository.save(new RangerStatusChange(ranger.getId(), previous, status, source));
        }
    }

    @Transactional
    public void recordFirstStatus(Ranger ranger, StatusSource source) {
        statusChangeRepository.save(new RangerStatusChange(ranger.getId(), null, ranger.getStatus(), source));
    }
}
