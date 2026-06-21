package com.eventledger.gateway.client;

import com.eventledger.gateway.domain.Event;
import com.eventledger.gateway.dto.AccountServiceResponse;
import com.eventledger.gateway.dto.AccountBalanceResponse;
import com.eventledger.gateway.exception.AccountServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;

import java.util.function.Supplier;

@Slf4j
@Component
public class AccountServiceClient {
    private final RestTemplate restTemplate;
    private final CircuitBreaker circuitBreaker;
    private final String accountServiceUrl;

    public AccountServiceClient(
            RestTemplate restTemplate,
            CircuitBreaker circuitBreaker,
            @Value("${account-service.url:http://account-service:8081}") String accountServiceUrl) {
        this.restTemplate = restTemplate;
        this.circuitBreaker = circuitBreaker;
        this.accountServiceUrl = accountServiceUrl;

        setupCircuitBreakerListeners();
    }

    public AccountServiceResponse applyTransaction(Event event, String traceId) {
        try {
            return CircuitBreaker.decorateSupplier(
                    circuitBreaker,
                    () -> executeTransaction(event, traceId)
            ).get();
        } catch (CallNotPermittedException e) {
            throw new AccountServiceUnavailableException("Account Service circuit breaker is open", e);
        } catch (RuntimeException e) {
            throw new AccountServiceUnavailableException("Account Service is unavailable", e);
        }
    }

    public AccountBalanceResponse getBalance(String accountId, String traceId) {
        try {
            return CircuitBreaker.decorateSupplier(circuitBreaker, () -> {
                org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
                headers.set("X-Trace-ID", traceId);
                var entity = new org.springframework.http.HttpEntity<Void>(headers);
                return restTemplate.exchange(
                        accountServiceUrl + "/accounts/" + accountId + "/balance",
                        org.springframework.http.HttpMethod.GET,
                        entity,
                        AccountBalanceResponse.class
                ).getBody();
            }).get();
        } catch (RuntimeException e) {
            throw new AccountServiceUnavailableException("Account Service is unavailable", e);
        }
    }

    private AccountServiceResponse executeTransaction(Event event, String traceId) {
        try {
            String url = accountServiceUrl + "/accounts/" + event.getAccountId() + "/transactions";
            
            if (url == null || event.getEventId() == null) {
                throw new IllegalArgumentException("Invalid event data or service URL");
            }

            TransactionRequest request = new TransactionRequest(
                    event.getEventId(),
                    event.getType().toString(),
                    event.getAmount(),
                    event.getEventTimestamp()
            );

            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.set("X-Trace-ID", traceId);
            org.springframework.http.HttpEntity<TransactionRequest> requestEntity = 
                    new org.springframework.http.HttpEntity<>(request, headers);

            org.springframework.http.ResponseEntity<AccountServiceResponse> response = restTemplate.postForEntity(
                    url,
                    requestEntity,
                    AccountServiceResponse.class
            );

            if (response == null || response.getBody() == null) {
                log.error("Empty response body from Account Service for event: {}", event.getEventId());
                throw new RuntimeException("Account Service returned empty response");
            }

            log.info("Transaction applied successfully for event: {} with status: {}", 
                    event.getEventId(), response.getStatusCode());
            
            return response.getBody();
        } catch (RestClientException e) {
            log.error("Communication error with Account Service for event {}: {}", 
                    event.getEventId(), e.getMessage());
            throw e;
        }
    }

    private void setupCircuitBreakerListeners() {
        circuitBreaker.getEventPublisher()
                .onStateTransition(event -> {
                    log.warn("Circuit breaker state changed from {} to {} for Account Service",
                            event.getStateTransition().getFromState(),
                            event.getStateTransition().getToState());
                });
    }

    public record TransactionRequest(
            String eventId,
            String type,
            java.math.BigDecimal amount,
            java.time.Instant eventTimestamp
    ) {}
}
