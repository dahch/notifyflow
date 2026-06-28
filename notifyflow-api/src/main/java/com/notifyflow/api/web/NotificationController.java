package com.notifyflow.api.web;

import com.notifyflow.api.application.NotificationNotFoundOrNotReplayableException;
import com.notifyflow.api.application.NotificationReplayService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationReplayService replayService;

    public NotificationController(NotificationReplayService replayService) {
        this.replayService = replayService;
    }

    @PostMapping("/{id}/replay")
    public ResponseEntity<Map<String, Object>> replay(@PathVariable UUID id) {
        replayService.replay(id);
        return ResponseEntity.ok(Map.of(
                "id", id.toString(),
                "status", "REPLAYED"
        ));
    }
}
