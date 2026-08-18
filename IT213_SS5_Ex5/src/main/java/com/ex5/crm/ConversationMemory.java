package com.ex5.crm;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ConversationMemory {

    private final Map<String, String> customerIds = new ConcurrentHashMap<>();

    public String getCustomerId(String conversationId) {
        return customerIds.get(conversationId);
    }

    public void rememberCustomerId(String conversationId, String customerId) {
        customerIds.put(conversationId, customerId);
    }
}
