package com.notifyflow.processor.application;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Service
public class MetricsService {

    private static final Logger log = LoggerFactory.getLogger(MetricsService.class);

    private final MeterRegistry meterRegistry;
    private final ConcurrentMap<String, Counter> counters = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, Timer> timers = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, java.util.concurrent.atomic.AtomicLong> gauges = new ConcurrentHashMap<>();

    public MetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void incrementEventsReceived(String tenant, String eventType, String sourcePlatform) {
        Counter counter = counters.computeIfAbsent("events.received",
                k -> Counter.builder("notifyflow.events.received.total")
                        .description("Total domain events received")
                        .register(meterRegistry));
        counter.increment();
    }

    public void incrementNotificationDispatched(String tenant, String channelType, String provider, String status) {
        Counter counter = counters.computeIfAbsent("notifications.dispatched",
                k -> Counter.builder("notifyflow.notifications.dispatched.total")
                        .description("Total notifications dispatched by channel and status")
                        .tag("tenant", tenant)
                        .tag("channelType", channelType)
                        .tag("provider", provider != null ? provider : "unknown")
                        .tag("status", status)
                        .register(meterRegistry));
        counter.increment();
    }

    public void incrementDlq(String tenant) {
        Counter counter = counters.computeIfAbsent("notifications.dlq." + tenant,
                k -> Counter.builder("notifyflow.notifications.dlq.total")
                        .description("Total events published to DLQ")
                        .tag("tenant", tenant)
                        .register(meterRegistry));
        counter.increment();
    }

    public void incrementDuplicate(String tenant) {
        Counter counter = counters.computeIfAbsent("notifications.duplicate." + tenant,
                k -> Counter.builder("notifyflow.notifications.duplicate.total")
                        .description("Total duplicate events detected")
                        .tag("tenant", tenant)
                        .register(meterRegistry));
        counter.increment();
    }

    public void incrementInboundAdapter(String tenant, String platform, String status) {
        Counter counter = counters.computeIfAbsent("inbound.adapter." + tenant + "." + platform,
                k -> Counter.builder("notifyflow.events.inbound.adapter.total")
                        .description("Total inbound adapter events")
                        .tag("tenant", tenant)
                        .tag("platform", platform)
                        .tag("status", status)
                        .register(meterRegistry));
        counter.increment();
    }

    public long recordDispatchDuration(String channelType, String provider, long durationMs) {
        Timer timer = timers.computeIfAbsent("dispatch." + channelType + "." + provider,
                k -> Timer.builder("notifyflow.dispatch.duration.seconds")
                        .description("Dispatch duration in seconds")
                        .tag("channelType", channelType)
                        .tag("provider", provider != null ? provider : "unknown")
                        .register(meterRegistry));
        timer.record(durationMs, TimeUnit.MILLISECONDS);
        return durationMs;
    }

    public void recordRoutingDuration(long durationMs) {
        Timer timer = timers.computeIfAbsent("routing.evaluation",
                k -> Timer.builder("notifyflow.routing.evaluation.duration.seconds")
                        .description("Rule evaluation duration in seconds")
                        .register(meterRegistry));
        timer.record(durationMs, TimeUnit.MILLISECONDS);
    }

    public void setRulesActiveCount(String tenant, int count) {
        String key = "rules.active." + tenant;
        gauges.computeIfAbsent(key,
                        k -> meterRegistry.gauge("notifyflow.rules.active.count",
                                Tags.of("tenant", tenant), new java.util.concurrent.atomic.AtomicLong()))
                .set(count);
    }

    public void setScheduledPending(String tenant, int count) {
        String key = "scheduled.pending." + tenant;
        gauges.computeIfAbsent(key,
                        k -> meterRegistry.gauge("notifyflow.notifications.scheduled.pending",
                                Tags.of("tenant", tenant), new java.util.concurrent.atomic.AtomicLong()))
                .set(count);
    }
}
