package com.notifyflow.processor.infrastructure.dispatch;

import com.notifyflow.common.domain.ChannelType;
import com.notifyflow.common.domain.DispatchResult;
import com.notifyflow.common.domain.RenderedNotification;

public interface ChannelDispatcher {

    ChannelType supports();

    DispatchResult dispatch(RenderedNotification notification);
}
