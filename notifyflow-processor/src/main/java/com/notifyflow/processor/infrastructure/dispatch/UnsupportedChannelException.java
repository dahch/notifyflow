package com.notifyflow.processor.infrastructure.dispatch;

import com.notifyflow.common.domain.ChannelType;

public class UnsupportedChannelException extends RuntimeException {

    private final ChannelType channelType;

    public UnsupportedChannelException(ChannelType channelType) {
        super("No dispatcher registered for channel type: " + channelType);
        this.channelType = channelType;
    }

    public ChannelType getChannelType() {
        return channelType;
    }
}
