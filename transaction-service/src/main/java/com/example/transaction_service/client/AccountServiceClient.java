package com.example.transaction_service.client;

import com.example.transaction_service.dto.AccountNumberResponse;
import com.example.transaction_service.dto.AccountOperationRequest;
import com.example.transaction_service.dto.AccountOperationResponse;
import jakarta.ws.rs.core.HttpHeaders;
import org.antlr.v4.runtime.Token;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Collections;
import java.util.List;

@Component
public class AccountServiceClient {
    private final RestClient restClient;

    public AccountServiceClient(
            @Value("${account-service.base-url}") String baseUrl,
            @Value("${account-service.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${account-service.read-timeout-ms:5000}") int readTimeoutMs) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    public AccountOperationResponse post(AccountOperationRequest operation) {
        return restClient.post()
                .uri("/api/v1/accounts/operations")
                .body(operation)
                .retrieve()
                .body(AccountOperationResponse.class);
    }

    public AccountOperationResponse get(String reference) {
        return restClient.get()
                .uri("/api/v1/accounts/operations/{reference}", reference)
                .retrieve()
                .body(AccountOperationResponse.class);
    }
    public List<AccountNumberResponse> getMyAccountNumbers(Jwt jwt) {

        return restClient.get()
                .uri("/api/v1/accounts/getAccountNumbers")
                .header(HttpHeaders.AUTHORIZATION,"Bearer " + jwt.getTokenValue())
                .retrieve()
                .body(new ParameterizedTypeReference<List<AccountNumberResponse>>() {});
    }

    public AccountNumberResponse getTransferTarget(String reference, Jwt jwt) {
        return restClient.get()
                .uri("/api/v1/accounts/transfer-target/{reference}", reference)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.getTokenValue())
                .retrieve()
                .body(AccountNumberResponse.class);
    }
}
