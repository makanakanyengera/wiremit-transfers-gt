package com.wiremit.transfers;

import java.time.LocalDateTime;

/** A transfer row. Plain record - Spring's Jackson mapping handles the JSON. */
public record Transfer(
        long id,
        long customerId,
        long recipientId,
        double amount,
        double fee,
        double total,
        String status,
        LocalDateTime createdAt) {
}
