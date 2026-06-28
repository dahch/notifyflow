package com.notifyflow.processor.application;

import com.notifyflow.processor.domain.routing.Rule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

@Service
public class ScheduleCheckerService {

    private static final Logger log = LoggerFactory.getLogger(ScheduleCheckerService.class);

    public boolean isWithinWindow(Rule rule, Instant now) {
        if (!rule.hasSchedule()) {
            return true;
        }

        try {
            ZoneId zone = ZoneId.of(rule.scheduleTz());
            ZonedDateTime zonedNow = now.atZone(zone);
            DayOfWeek today = zonedNow.getDayOfWeek();
            LocalTime nowTime = zonedNow.toLocalTime();

            if (rule.scheduleDays() != null && !rule.scheduleDays().isEmpty()) {
                int todayValue = today.getValue();
                if (!rule.scheduleDays().contains(todayValue)) {
                    log.debug("Schedule: today ({}) not in allowed days {}", todayValue, rule.scheduleDays());
                    return false;
                }
            }

            if (rule.scheduleFrom() != null && rule.scheduleUntil() != null) {
                LocalTime from = rule.scheduleFrom();
                LocalTime until = rule.scheduleUntil();

                if (from.isBefore(until)) {
                    boolean within = !nowTime.isBefore(from) && !nowTime.isAfter(until);
                    if (!within) {
                        log.debug("Schedule: time {} not within {}-{}", nowTime, from, until);
                    }
                    return within;
                } else {
                    boolean within = !nowTime.isBefore(from) || !nowTime.isAfter(until);
                    if (!within) {
                        log.debug("Schedule: overnight window {} not within {}-{}", nowTime, from, until);
                    }
                    return within;
                }
            }

            return true;
        } catch (Exception e) {
            log.warn("Schedule check failed for rule={} tz={}", rule.id(), rule.scheduleTz(), e);
            return true;
        }
    }

    public Instant computeNextActivation(Rule rule, Instant now) {
        if (!rule.hasSchedule()) {
            return now;
        }

        ZoneId zone = ZoneId.of(rule.scheduleTz());
        ZonedDateTime zonedNow = now.atZone(zone);

        if (rule.scheduleFrom() == null) {
            return findNextAllowedDay(zonedNow, rule);
        }

        LocalTime nowTime = zonedNow.toLocalTime();

        if (nowTime.isBefore(rule.scheduleFrom())) {
            return zonedNow.with(rule.scheduleFrom()).toInstant();
        }

        return findNextAllowedDay(zonedNow.plusDays(1).with(rule.scheduleFrom()), rule);
    }

    private Instant findNextAllowedDay(ZonedDateTime from, Rule rule) {
        if (rule.scheduleDays() == null || rule.scheduleDays().isEmpty()) {
            return from.toInstant();
        }
        ZonedDateTime cursor = from;
        for (int i = 0; i < 14; i++) {
            int dayValue = cursor.getDayOfWeek().getValue();
            if (rule.scheduleDays().contains(dayValue)) {
                return cursor.toInstant();
            }
            cursor = cursor.plusDays(1);
        }
        return from.toInstant();
    }
}
