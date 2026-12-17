// SPDX-License-Identifier: MIT OR LGPL-2.1-or-later OR GPL-2.0-or-later
package earth.exponential.client.internal;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import earth.exponential.client.ExponentialApiException;
import earth.exponential.client.ExponentialResponse;
import earth.exponential.client.error.Problems;
import earth.exponential.client.model.Problem;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

/**
 * Sends the requests of the generated operations with {@link HttpClient} and reads the answers with Jackson. Not
 * part of the API (the package is not exported by the module); {@link earth.exponential.client.ExponentialClient}
 * creates it.
 */
public final class Transport {

    private static final String ACCEPT = "application/json, application/problem+json;q=0.9";

    private final String baseUrl;
    private final HttpClient httpClient;
    private final ObjectMapper mapper;
    private final Supplier<String> token;
    private final Duration timeout;
    private final Map<String, String> headers;

    /**
     * A transport.
     *
     * @param baseUrl the API root without a trailing slash
     * @param httpClient the HTTP client
     * @param mapper the JSON mapper
     * @param token the bearer token for each request, or {@code null}; it may return {@code null}
     * @param timeout the timeout of each request, or {@code null} for none
     * @param headers headers sent with every request (User-Agent ...)
     */
    public Transport(String baseUrl, HttpClient httpClient, ObjectMapper mapper, Supplier<String> token,
            Duration timeout, Map<String, String> headers) {
        this.baseUrl = Objects.requireNonNull(baseUrl, "baseUrl");
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.token = token;
        this.timeout = timeout;
        this.headers = Map.copyOf(headers);
    }

    /**
     * Sends a request and waits for the answer.
     *
     * @param request the request
     * @param type the type of the value of a success
     * @param <T> the type of the value
     * @return the answer
     */
    public <T> ExponentialResponse<T> send(ApiRequest request, TypeReference<T> type) {
        HttpRequest http = build(request);
        HttpResponse<byte[]> response;
        try {
            response = httpClient.send(http, HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new ExponentialApiException(request.method() + " " + http.uri() + ": " + e, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ExponentialApiException(request.method() + " " + http.uri() + ": interrupted", e);
        }
        return read(response, type);
    }

    /**
     * Sends a request without waiting.
     *
     * @param request the request
     * @param type the type of the value of a success
     * @param <T> the type of the value
     * @return the answer, later; completes exceptionally with an {@link ExponentialApiException}
     */
    public <T> CompletableFuture<ExponentialResponse<T>> sendAsync(ApiRequest request, TypeReference<T> type) {
        HttpRequest http;
        try {
            http = build(request);
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
        return httpClient.sendAsync(http, HttpResponse.BodyHandlers.ofByteArray())
                .handle((response, error) -> {
                    if (error != null) {
                        Throwable cause = error instanceof CompletionException && error.getCause() != null
                                ? error.getCause() : error;
                        throw new ExponentialApiException(request.method() + " " + http.uri() + ": " + cause, cause);
                    }
                    return read(response, type);
                });
    }

    private HttpRequest build(ApiRequest request) {
        HttpRequest.BodyPublisher publisher = HttpRequest.BodyPublishers.noBody();
        if (request.body() != null) {
            try {
                publisher = HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(request.body()));
            } catch (JsonProcessingException e) {
                throw new ExponentialApiException(request.method() + " " + request.pathAndQuery()
                        + ": the body cannot be written as JSON: " + e.getOriginalMessage(), e);
            }
        }
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + request.pathAndQuery()))
                .method(request.method(), publisher)
                .header("Accept", ACCEPT);
        if (request.body() != null) {
            builder.header("Content-Type", "application/json");
        }
        if (timeout != null) {
            builder.timeout(timeout);
        }
        headers.forEach(builder::setHeader);
        String bearer = token == null ? null : token.get();
        if (bearer != null && !bearer.isEmpty()) {
            builder.setHeader("Authorization", "Bearer " + bearer);
        }
        request.headers().forEach(builder::setHeader);
        return builder.build();
    }

    private <T> ExponentialResponse<T> read(HttpResponse<byte[]> response, TypeReference<T> type) {
        int status = response.statusCode();
        byte[] body = response.body() == null ? new byte[0] : response.body();
        if (status == 304) {
            return new ExponentialResponse<>(status, null, response.headers());
        }
        if (status >= 200 && status < 300) {
            if (body.length == 0) {
                return new ExponentialResponse<>(status, null, response.headers());
            }
            try {
                return new ExponentialResponse<>(status, mapper.readValue(body, type), response.headers());
            } catch (IOException e) {
                throw new ExponentialApiException("the answer of " + response.request().uri()
                        + " is not the JSON the contract describes: " + e.getMessage(), e);
            }
        }
        String text = new String(body, StandardCharsets.UTF_8);
        Problem problem = null;
        String contentType = response.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT);
        if (contentType.contains("json") && body.length > 0) {
            try {
                problem = mapper.readValue(body, Problem.class);
            } catch (IOException | RuntimeException e) {
                problem = null;
            }
        }
        throw Problems.of(status, problem, response.headers(), text);
    }
}
