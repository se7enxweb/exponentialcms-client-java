// SPDX-License-Identifier: MIT OR LGPL-2.1-or-later OR GPL-2.0-or-later
package earth.exponential.client;

import earth.exponential.client.model.Problem;
import earth.exponential.client.model.ProblemCode;
import java.net.http.HttpHeaders;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * An answer that is not a success, with its RFC 9457 problem. Each problem response of the contract has its own
 * subclass in {@code earth.exponential.client.error}: {@code BadRequestException} (400),
 * {@code UnauthorizedException} (401), {@code ForbiddenException} (403), {@code NotFoundException} (404),
 * {@code TooManyRequestsException} (429); another status (500 ...) is this class itself.
 */
public class ExponentialProblemException extends ExponentialApiException {

    private static final long serialVersionUID = 1L;

    private final int status;
    private final transient Problem problem;
    private final transient HttpHeaders headers;
    private final String body;

    /**
     * An exception for an answer.
     *
     * @param status the HTTP status
     * @param problem the problem the server sent, or {@code null} when the body was not one
     * @param headers the headers of the answer
     * @param body the body of the answer as text
     */
    public ExponentialProblemException(int status, Problem problem, HttpHeaders headers, String body) {
        super(message(status, problem));
        this.status = status;
        this.problem = problem;
        this.headers = headers;
        this.body = body == null ? "" : body;
    }

    private static String message(int status, Problem problem) {
        if (problem == null) {
            return "HTTP " + status;
        }
        String text = status + " " + problem.title() + " (" + problem.code() + ")";
        return problem.detail() == null ? text : text + ": " + problem.detail();
    }

    /**
     * The HTTP status.
     *
     * @return 400, 404, 429, 500 ...
     */
    public int status() {
        return status;
    }

    /**
     * The RFC 9457 problem of the answer.
     *
     * @return the problem, or {@code null} when the body was not one (a proxy's error page ...)
     */
    public Problem problem() {
        return problem;
    }

    /**
     * The problem's code.
     *
     * @return the code, {@link ProblemCode#UNKNOWN} for a code newer than this client, {@code null} without a problem
     */
    public ProblemCode problemCode() {
        return problem == null ? null : problem.code();
    }

    /**
     * The problem's title.
     *
     * @return the title, or {@code null}
     */
    public String title() {
        return problem == null ? null : problem.title();
    }

    /**
     * The problem's detail.
     *
     * @return the detail, or {@code null}
     */
    public String detail() {
        return problem == null ? null : problem.detail();
    }

    /**
     * The id of the request in the server's log.
     *
     * @return the id, or {@code null}
     */
    public String requestId() {
        return problem == null ? null : problem.requestId();
    }

    /**
     * How long to wait before the next request (Retry-After, with 429 and 503).
     *
     * @return the wait, if the answer names one
     */
    public Optional<Duration> retryAfter() {
        Optional<String> value = headers == null ? Optional.empty() : headers.firstValue("Retry-After");
        if (value.isEmpty()) {
            return Optional.empty();
        }
        String text = value.get().trim();
        try {
            return Optional.of(Duration.ofSeconds(Long.parseLong(text)));
        } catch (NumberFormatException e) {
            try {
                ZonedDateTime when = ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME);
                Duration wait = Duration.between(ZonedDateTime.now(when.getZone()), when);
                return Optional.of(wait.isNegative() ? Duration.ZERO : wait);
            } catch (DateTimeParseException e2) {
                return Optional.empty();
            }
        }
    }

    /**
     * The headers of the answer.
     *
     * @return the headers, or {@code null} after deserialization
     */
    public HttpHeaders headers() {
        return headers;
    }

    /**
     * The body of the answer as text.
     *
     * @return the body, empty when there was none
     */
    public String body() {
        return body;
    }
}
