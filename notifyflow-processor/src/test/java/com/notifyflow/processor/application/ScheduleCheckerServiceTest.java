package com.notifyflow.processor.application;

import com.notifyflow.common.domain.TenantId;
import com.notifyflow.processor.domain.routing.Rule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ScheduleCheckerService")
class ScheduleCheckerServiceTest {

    private static final TenantId TENANT = TenantId.random();
    private static final UUID RULE_ID = UUID.randomUUID();
    private static final UUID CHANNEL_ID = UUID.randomUUID();

    private final ScheduleCheckerService service = new ScheduleCheckerService();

    private Rule scheduledRule(String tz, List<Integer> days, LocalTime from, LocalTime until) {
        return new Rule(RULE_ID, TENANT, "scheduled", "test.event", null,
                List.of(CHANNEL_ID), null, 0, true, tz, days, from, until, null, null);
    }

    private Rule unscheduledRule() {
        return new Rule(RULE_ID, TENANT, "always", "test.event", null,
                List.of(CHANNEL_ID), null, 0, true, null, null, null, null, null, null);
    }

    @Nested
    @DisplayName("No schedule → always within window")
    class NoSchedule {

        @Test
        @DisplayName("rule without schedule → always in window")
        void noScheduleAlwaysInWindow() {
            Rule rule = unscheduledRule();

            assertThat(service.isWithinWindow(rule, Instant.now())).isTrue();
        }
    }

    @Nested
    @DisplayName("Day-based schedule")
    class DaySchedule {

        @Test
        @DisplayName("today is in allowed days → within window")
        void todayInAllowedDays() {
            ZonedDateTime now = ZonedDateTime.now(ZoneId.of("Europe/Madrid"));
            int todayValue = now.getDayOfWeek().getValue();

            Rule rule = scheduledRule("Europe/Madrid", List.of(todayValue),
                    LocalTime.of(0, 0), LocalTime.of(23, 59));

            assertThat(service.isWithinWindow(rule, now.toInstant())).isTrue();
        }

        @Test
        @DisplayName("today is not in allowed days → outside window")
        void todayNotInAllowedDays() {
            ZonedDateTime now = ZonedDateTime.now(ZoneId.of("Europe/Madrid"));
            int todayValue = now.getDayOfWeek().getValue();
            int notToday = todayValue == 7 ? 1 : todayValue + 1;

            Rule rule = scheduledRule("Europe/Madrid", List.of(notToday),
                    LocalTime.of(0, 0), LocalTime.of(23, 59));

            assertThat(service.isWithinWindow(rule, now.toInstant())).isFalse();
        }
    }

    @Nested
    @DisplayName("Time window schedule")
    class TimeWindow {

        @Test
        @DisplayName("within time window → true")
        void withinWindow() {
            ZonedDateTime now = ZonedDateTime.of(2026, 6, 29, 14, 0, 0, 0, ZoneId.of("Europe/Madrid"));
            Rule rule = scheduledRule("Europe/Madrid", List.of(1, 2, 3, 4, 5),
                    LocalTime.of(9, 0), LocalTime.of(18, 0));

            assertThat(service.isWithinWindow(rule, now.toInstant())).isTrue();
        }

        @Test
        @DisplayName("before time window → false")
        void beforeWindow() {
            ZonedDateTime now = ZonedDateTime.of(2026, 6, 29, 7, 0, 0, 0, ZoneId.of("Europe/Madrid"));
            Rule rule = scheduledRule("Europe/Madrid", List.of(1, 2, 3, 4, 5),
                    LocalTime.of(9, 0), LocalTime.of(18, 0));

            assertThat(service.isWithinWindow(rule, now.toInstant())).isFalse();
        }

        @Test
        @DisplayName("after time window → false")
        void afterWindow() {
            ZonedDateTime now = ZonedDateTime.of(2026, 6, 29, 19, 0, 0, 0, ZoneId.of("Europe/Madrid"));
            Rule rule = scheduledRule("Europe/Madrid", List.of(1, 2, 3, 4, 5),
                    LocalTime.of(9, 0), LocalTime.of(18, 0));

            assertThat(service.isWithinWindow(rule, now.toInstant())).isFalse();
        }
    }

    @Nested
    @DisplayName("computeNextActivation")
    class NextActivation {

        @Test
        @DisplayName("before window → next activation is window start today")
        void beforeWindowReturnsStart() {
            ZonedDateTime now = ZonedDateTime.of(2026, 6, 29, 7, 0, 0, 0, ZoneId.of("Europe/Madrid"));
            Rule rule = scheduledRule("Europe/Madrid", List.of(1, 2, 3, 4, 5),
                    LocalTime.of(9, 0), LocalTime.of(18, 0));

            Instant next = service.computeNextActivation(rule, now.toInstant());

            ZonedDateTime expected = now.with(LocalTime.of(9, 0));
            assertThat(next).isEqualTo(expected.toInstant());
        }

        @Test
        @DisplayName("after window → next activation is window start next allowed day")
        void afterWindowReturnsNextDay() {
            ZonedDateTime now = ZonedDateTime.of(2026, 6, 29, 19, 0, 0, 0, ZoneId.of("Europe/Madrid"));
            Rule rule = scheduledRule("Europe/Madrid", List.of(1, 2, 3, 4, 5),
                    LocalTime.of(9, 0), LocalTime.of(18, 0));

            Instant next = service.computeNextActivation(rule, now.toInstant());

            ZonedDateTime expected = now.plusDays(1).with(LocalTime.of(9, 0));
            assertThat(next).isEqualTo(expected.toInstant());
        }
    }
}
