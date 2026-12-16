// SPDX-License-Identifier: MIT OR LGPL-2.1-or-later OR GPL-2.0-or-later
package earth.exponential.client;

/**
 * The content API could not be used: the server cannot be reached, or its answer is not what the contract
 * describes. An answer with a problem (404, 429 ...) is the subclass {@link ExponentialProblemException}.
 *
 * <p>Unchecked. The asynchronous operations complete exceptionally with it (wrapped in a
 * {@link java.util.concurrent.CompletionException} where {@link java.util.concurrent.CompletableFuture} does so).</p>
 */
public class ExponentialApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * An exception.
     *
     * @param message what went wrong
     * @param cause the cause, or {@code null}
     */
    public ExponentialApiException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * An exception without a cause.
     *
     * @param message what went wrong
     */
    public ExponentialApiException(String message) {
        super(message);
    }
}
