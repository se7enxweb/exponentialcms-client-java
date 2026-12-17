// SPDX-License-Identifier: MIT OR LGPL-2.1-or-later OR GPL-2.0-or-later
package earth.exponential.client.internal;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * One request of an operation: method, path template, parameters and the JSON body. Built by the generated operations; not part of
 * the API (the package is not exported by the module).
 */
public final class ApiRequest {

    private final String method;
    private final String pathTemplate;
    private final Map<String, String> pathParams = new LinkedHashMap<>();
    private final List<String[]> query = new ArrayList<>();
    private final Map<String, String> headers = new LinkedHashMap<>();
    private Object body;

    /**
     * A request.
     *
     * @param method the HTTP method
     * @param pathTemplate the path below the API root, with {name} for the path parameters
     */
    public ApiRequest(String method, String pathTemplate) {
        this.method = Objects.requireNonNull(method, "method");
        this.pathTemplate = Objects.requireNonNull(pathTemplate, "pathTemplate");
    }

    /**
     * Sets a path parameter.
     *
     * @param name the name in the template
     * @param value the value; encoded as one path segment
     * @return this request
     */
    public ApiRequest pathParam(String name, Object value) {
        pathParams.put(name, String.valueOf(Objects.requireNonNull(value, name)));
        return this;
    }

    /**
     * Adds a query parameter; {@code null} is left out. A list is sent comma separated (style form, explode
     * false): {@code functions=content/read,content/edit}.
     *
     * @param name the name
     * @param value the value, or {@code null}
     * @return this request
     */
    public ApiRequest query(String name, Object value) {
        if (value instanceof Collection) {
            StringBuilder joined = new StringBuilder();
            for (Object item : (Collection<?>) value) {
                if (joined.length() > 0) {
                    joined.append(',');
                }
                joined.append(item);
            }
            query.add(new String[] {name, joined.toString()});
        } else if (value != null) {
            query.add(new String[] {name, String.valueOf(value)});
        }
        return this;
    }

    /**
     * Sets the request body, sent as JSON ({@code application/json}); {@code null} sends none.
     *
     * @param body the value to write as JSON, or {@code null}
     * @return this request
     */
    public ApiRequest body(Object body) {
        this.body = body;
        return this;
    }

    /**
     * The request body.
     *
     * @return the value to write as JSON, or {@code null} for none
     */
    public Object body() {
        return body;
    }

    /**
     * Sets a header; {@code null} is left out.
     *
     * @param name the name
     * @param value the value, or {@code null}
     * @return this request
     */
    public ApiRequest header(String name, Object value) {
        if (value != null) {
            headers.put(name, String.valueOf(value));
        }
        return this;
    }

    /**
     * The HTTP method.
     *
     * @return the method
     */
    public String method() {
        return method;
    }

    /**
     * The headers of the operation (If-None-Match ...).
     *
     * @return the headers
     */
    public Map<String, String> headers() {
        return Collections.unmodifiableMap(headers);
    }

    /**
     * The path with its parameters and the query string, below the API root.
     *
     * @return for example {@code /locations/2/children?limit=10}
     */
    public String pathAndQuery() {
        StringBuilder path = new StringBuilder();
        int i = 0;
        while (i < pathTemplate.length()) {
            char c = pathTemplate.charAt(i);
            int end = c == '{' ? pathTemplate.indexOf('}', i) : -1;
            if (end > i) {
                String name = pathTemplate.substring(i + 1, end);
                String value = pathParams.get(name);
                if (value == null) {
                    throw new IllegalStateException("the path parameter " + name + " is not set");
                }
                path.append(encode(value));
                i = end + 1;
            } else {
                path.append(c);
                i++;
            }
        }
        String separator = "?";
        for (String[] pair : query) {
            path.append(separator).append(encode(pair[0])).append('=').append(encode(pair[1]));
            separator = "&";
        }
        return path.toString();
    }

    /**
     * Percent-encodes a path segment or query component (a space is %20, not +).
     *
     * @param value the text
     * @return the encoded text
     */
    static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20").replace("%7E", "~");
    }
}
