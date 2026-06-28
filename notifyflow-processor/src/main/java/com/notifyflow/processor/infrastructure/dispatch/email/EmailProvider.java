package com.notifyflow.processor.infrastructure.dispatch.email;

import com.notifyflow.processor.domain.dispatch.EmailMessage;
import com.notifyflow.processor.domain.dispatch.EmailResult;

import java.util.Map;

public interface EmailProvider {

    String name();

    EmailResult send(EmailMessage message, Map<String, Object> config);
}
