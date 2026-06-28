package com.notifyflow.api.web;

import com.notifyflow.api.application.EventIngestionService;
import com.notifyflow.common.dto.EventMessageDto;
import com.notifyflow.common.dto.EventResponseDto;
import jakarta.validation.Valid;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events")
public class EventController {

    private final EventIngestionService ingestionService;

    public EventController(EventIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping
    public ResponseEntity<EventResponseDto> ingest(@Valid @RequestBody EventMessageDto dto) {
        String traceId = MDC.get("traceId");
        if (traceId == null) {
            traceId = UUID.randomUUID().toString();
        }
        String tenantId = MDC.get("tenantId");
        if (tenantId == null || "unknown".equals(tenantId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    new EventResponseDto(dto.eventId(), "UNAUTHORIZED", traceId));
        }

        EventResponseDto response = ingestionService.ingest(dto, tenantId, traceId);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of(
                "error", "Bad Request",
                "message", e.getMessage(),
                "timestamp", Instant.now().toString()
        ));
    }
}
