package com.eventledger.gateway.domain;

public enum TransactionType {
    CREDIT,
    DEBIT;

    public static TransactionType from(String value) {
        try {
            return TransactionType.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
