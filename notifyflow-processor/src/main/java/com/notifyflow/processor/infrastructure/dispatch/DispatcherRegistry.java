package com.notifyflow.processor.infrastructure.dispatch;

import com.notifyflow.common.domain.ChannelType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
public class DispatcherRegistry {

    private final Map<ChannelType, ChannelDispatcher> dispatchers;

    public DispatcherRegistry(List<ChannelDispatcher> dispatcherList) {
        this.dispatchers = dispatcherList.stream()
                .collect(Collectors.toMap(ChannelDispatcher::supports, d -> d));
    }

    public ChannelDispatcher get(ChannelType type) {
        return Optional.ofNullable(dispatchers.get(type))
                .orElseThrow(() -> new UnsupportedChannelException(type));
    }
}
