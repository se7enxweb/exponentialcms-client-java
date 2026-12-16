// SPDX-License-Identifier: MIT OR LGPL-2.1-or-later OR GPL-2.0-or-later
package earth.exponential.client;

import earth.exponential.client.api.Contract;
import java.net.http.HttpHeaders;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A successful answer of the content API: status, headers and value.
 *
 * <p>{@link #notModified()} is true for 304 Not Modified (a conditional request with an ETag that is still
 * current); then {@link #body()} is {@code null}.</p>
 *
 * @param <T> the type of the value
 */
public final class ExponentialResponse<T> {

    private final int statusCode;
    private final T body;
    private final HttpHeaders headers;

    /**
     * An answer.
     *
     * @param statusCode the HTTP status
     * @param body the value, or {@code null} for 304
     * @param headers the headers
     */
    public ExponentialResponse(int statusCode, T body, HttpHeaders headers) {
        this.statusCode = statusCode;
        this.body = body;
        this.headers = Objects.requireNonNull(headers, "headers");
    }

    /**
     * The HTTP status.
     *
     * @return 200, 304 ...
     */
    public int statusCode() {
        return statusCode;
    }

    /**
     * The value.
     *
     * @return the value, {@code null} when {@link #notModified()}
     */
    public T body() {
        return body;
    }

    /**
     * The value, or an exception when the answer has none.
     *
     * @return the value
     * @throws IllegalStateException when the answer is 304 Not Modified
     */
    public T require() {
        if (body == null) {
            throw new IllegalStateException("the answer (" + statusCode + ") has no value");
        }
        return body;
    }

    /**
     * Whether the answer is 304 Not Modified: the ETag sent with If-None-Match is current.
     *
     * @return true for 304
     */
    public boolean notModified() {
        return statusCode == 304;
    }

    /**
     * All headers of the answer.
     *
     * @return the headers
     */
    public HttpHeaders headers() {
        return headers;
    }

    /**
     * The first value of a header.
     *
     * @param name the header name, in any case
     * @return the value, if the answer has the header
     */
    public Optional<String> header(String name) {
        return headers.firstValue(name);
    }

    /**
     * The version of this answer, for If-None-Match.
     *
     * @return the ETag header, or {@code null}
     */
    public String etag() {
        return headers.firstValue("ETag").orElse(null);
    }

    /**
     * The schema hash of the contract the answer follows (X-Exponential-Schema).
     *
     * @return the hash, or {@code null}
     */
    public String schemaHash() {
        return headers.firstValue("X-Exponential-Schema").orElse(null);
    }

    /**
     * Whether the server answered with a contract other than the one of this client: true when the answer names
     * a schema hash and it differs from {@link Contract#SCHEMA_HASH}. The client keeps working; a newer client
     * (or one generated from the site's own document) knows the newer fields.
     *
     * @return true when the server's contract is another
     */
    public boolean schemaDrift() {
        String hash = schemaHash();
        return hash != null && !hash.isEmpty() && !hash.equals(Contract.SCHEMA_HASH);
    }

    /**
     * The cache tags of the answer (X-Exponential-Cache-Tags), for purging a cache in front of the client.
     *
     * @return the tags, empty when the answer has none
     */
    public List<String> cacheTags() {
        List<String> tags = new ArrayList<>();
        for (String value : headers.allValues("X-Exponential-Cache-Tags")) {
            for (String tag : value.split("[,\\s]+")) {
                if (!tag.isEmpty()) {
                    tags.add(tag);
                }
            }
        }
        return Collections.unmodifiableList(tags);
    }

    @Override
    public String toString() {
        return "ExponentialResponse{status=" + statusCode + ", body=" + body + "}";
    }
}
