// SPDX-License-Identifier: MIT OR LGPL-2.1-or-later OR GPL-2.0-or-later
package earth.exponential.client;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import earth.exponential.client.api.Apis;
import earth.exponential.client.api.ClassesApi;
import earth.exponential.client.api.ContentApi;
import earth.exponential.client.api.Contract;
import earth.exponential.client.api.ContractApi;
import earth.exponential.client.api.GetContentParams;
import earth.exponential.client.api.ListChildrenParams;
import earth.exponential.client.api.ResolvePathParams;
import earth.exponential.client.api.SearchParams;
import earth.exponential.client.internal.Transport;
import earth.exponential.client.model.Content;
import earth.exponential.client.model.ContentClass;
import earth.exponential.client.model.ContentClassList;
import earth.exponential.client.model.ContentPage;
import earth.exponential.client.model.Version;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * The Exponential content REST API ({@code /api/content/v1}) for Java 11 and later.
 *
 * <pre>{@code
 * ExponentialClient client = ExponentialClient.create("https://www.example.com/api/content/v1");
 * Version version = client.version();
 * ContentPage page = client.children(2, new ListChildrenParams().limit(10).sort(Sort.PUBLISHED));
 * Content about = client.resolve("/About-us");
 * client.contentAsync(57).thenAccept(content -> System.out.println(content.name()));
 * }</pre>
 *
 * <p>Every operation is synchronous (it throws) and asynchronous ({@code ...Async}: a {@link CompletableFuture}
 * that completes exceptionally). The generated operations, with every parameter of the contract and the whole
 * answer ({@code ...WithResponse}: status, ETag, schema hash, cache tags), are {@link #apis()}, one class per
 * tag of the contract (GET, POST, PUT, PATCH and DELETE, with a typed JSON body), and for short
 * {@link #contentApi()}, {@link #contractApi()} and {@link #classesApi()}.</p>
 *
 * <p>An answer with a problem throws a subclass of {@link ExponentialProblemException}
 * ({@link earth.exponential.client.error.NotFoundException}, {@link earth.exponential.client.error.TooManyRequestsException}
 * ...); a server that cannot be reached throws {@link ExponentialApiException}.</p>
 *
 * <p>Thread safe: share one client per API root.</p>
 */
public final class ExponentialClient {

    private final String baseUrl;
    private final ObjectMapper mapper;
    private final Apis apis;
    private final ContentApi contentApi;
    private final ContractApi contractApi;
    private final ClassesApi classesApi;

    private ExponentialClient(Builder builder) {
        this.baseUrl = builder.baseUrl;
        this.mapper = builder.mapper != null ? builder.mapper : defaultObjectMapper();
        HttpClient http = builder.httpClient != null ? builder.httpClient
                : HttpClient.newBuilder()
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .connectTimeout(builder.connectTimeout)
                        .build();
        Map<String, String> headers = new LinkedHashMap<>(builder.headers);
        headers.putIfAbsent("User-Agent", "exponentialcms-client-java/" + Contract.CLIENT_VERSION);
        Transport transport = new Transport(baseUrl, http, mapper, builder.token, builder.timeout, headers);
        this.apis = new Apis(transport);
        this.contentApi = apis.content();
        this.contractApi = apis.contract();
        this.classesApi = apis.classes();
    }

    /**
     * A client with the defaults: a new {@link HttpClient}, anonymous requests.
     *
     * @param baseUrl the API root of the installation, e.g. {@code https://www.example.com/api/content/v1}
     * @return the client
     */
    public static ExponentialClient create(String baseUrl) {
        return builder(baseUrl).build();
    }

    /**
     * A builder for a client with a token, timeouts or an HTTP client of the application.
     *
     * @param baseUrl the API root of the installation, e.g. {@code https://www.example.com/api/content/v1}
     * @return the builder
     */
    public static Builder builder(String baseUrl) {
        return new Builder(baseUrl);
    }

    /**
     * The JSON mapper the client reads the answers with: unknown properties are ignored, unknown enumeration values
     * read as {@code UNKNOWN}, dates are {@link java.time.OffsetDateTime} with the server's offset.
     *
     * @return a new mapper
     */
    public static ObjectMapper defaultObjectMapper() {
        return JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DeserializationFeature.READ_UNKNOWN_ENUM_VALUES_USING_DEFAULT_VALUE)
                .disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build();
    }

    /**
     * The schema hash of the contract this client was generated from; an answer whose
     * {@link ExponentialResponse#schemaHash()} differs comes from a newer contract.
     *
     * @return the hash
     */
    public static String schemaHash() {
        return Contract.SCHEMA_HASH;
    }

    /**
     * The API root, without a trailing slash.
     *
     * @return the URL
     */
    public String baseUrl() {
        return baseUrl;
    }

    /**
     * The generated operations of every tag of the contract: {@code apis().editorial()}, {@code apis().media()},
     * {@code apis().access()} ...
     *
     * @return the operations
     */
    public Apis apis() {
        return apis;
    }

    /**
     * The generated content operations (content, locations, children, resolve, search) with every parameter.
     *
     * @return the operations
     */
    public ContentApi contentApi() {
        return contentApi;
    }

    /**
     * The generated contract operations (version, OpenAPI document).
     *
     * @return the operations
     */
    public ContractApi contractApi() {
        return contractApi;
    }

    /**
     * The generated class operations.
     *
     * @return the operations
     */
    public ClassesApi classesApi() {
        return classesApi;
    }

    // --- synchronous ------------------------------------------------------------------------------------------

    /**
     * The API version, the kernel version and the schema hashes (GET /version).
     *
     * @return the version
     */
    public Version version() {
        return contractApi.getVersion();
    }

    /**
     * A content by its id (GET /content/{contentId}).
     *
     * @param contentId the content object id
     * @return the content
     * @throws earth.exponential.client.error.NotFoundException when there is none, or it is not readable
     */
    public Content content(long contentId) {
        return contentApi.getContent(contentId);
    }

    /**
     * A content by its id, with a translation, image aliases or an ETag (GET /content/{contentId}).
     *
     * @param contentId the content object id
     * @param params the parameters, or {@code null}
     * @return the content; {@code null} when the ETag of {@code params} is current (304)
     */
    public Content content(long contentId, GetContentParams params) {
        return contentApi.getContent(contentId, params);
    }

    /**
     * A content, conditional: with the ETag of an earlier answer, the answer is
     * {@link ExponentialResponse#notModified()} when nothing changed.
     *
     * @param contentId the content object id
     * @param etag the ETag of an earlier answer, or {@code null}
     * @return the answer
     */
    public ExponentialResponse<Content> contentIfChanged(long contentId, String etag) {
        return contentApi.getContentWithResponse(contentId, new GetContentParams().ifNoneMatch(etag));
    }

    /**
     * A content by its remote id (GET /content/remote/{remoteId}).
     *
     * @param remoteId the remote id
     * @return the content
     */
    public Content contentByRemoteId(String remoteId) {
        return contentApi.getContentByRemoteId(remoteId);
    }

    /**
     * The content of a location (GET /locations/{locationId}).
     *
     * @param locationId the location (node) id
     * @return the content
     */
    public Content location(long locationId) {
        return contentApi.getLocation(locationId);
    }

    /**
     * The children of a location, the first page (GET /locations/{locationId}/children).
     *
     * @param locationId the location (node) id
     * @return the page
     */
    public ContentPage children(long locationId) {
        return contentApi.listChildren(locationId, null);
    }

    /**
     * A page of the children of a location (GET /locations/{locationId}/children).
     *
     * @param locationId the location (node) id
     * @param params limit, offset or cursor, sort, order, classes, depth ...; or {@code null}
     * @return the page
     */
    public ContentPage children(long locationId, ListChildrenParams params) {
        return contentApi.listChildren(locationId, params);
    }

    /**
     * Every child of a location, page after page, following {@link ContentPage#nextCursor()}. Lazy: a page is
     * requested when the stream reaches it.
     *
     * @param locationId the location (node) id
     * @param params the parameters of the first page (limit is the page size), or {@code null}
     * @return the children
     */
    public Stream<Content> allChildren(long locationId, ListChildrenParams params) {
        ListChildrenParams first = params == null ? new ListChildrenParams() : params.copy();
        return pages(cursor -> cursor == null
                ? contentApi.listChildren(locationId, first)
                : contentApi.listChildren(locationId, first.copy().offset((Long) null).cursor(cursor)));
    }

    /**
     * The content at a URL path of the site, e.g. {@code /About-us} (GET /resolve). The address is sent as
     * {@code urlAlias} and as the deprecated {@code path}: current kernels take {@code urlAlias}, older ones
     * require {@code path}.
     *
     * @param path the URL alias; {@code /} is the root of the siteaccess
     * @return the content
     */
    public Content resolve(String path) {
        return contentApi.resolvePath(resolveParams(path));
    }

    private static ResolvePathParams resolveParams(String path) {
        Objects.requireNonNull(path, "path");
        return new ResolvePathParams().urlAlias(path).path(path);
    }

    /**
     * A search, the first page (GET /search).
     *
     * @param query the words to search for
     * @return the page
     */
    public ContentPage search(String query) {
        return contentApi.search(query, null);
    }

    /**
     * A page of a search (GET /search).
     *
     * @param query the words to search for
     * @param params classes, parent location, limit, cursor ...; or {@code null}
     * @return the page
     */
    public ContentPage search(String query, SearchParams params) {
        return contentApi.search(query, params);
    }

    /**
     * The content classes (GET /classes).
     *
     * @return the classes and the schema hash
     */
    public ContentClassList classes() {
        return classesApi.listClasses();
    }

    /**
     * One content class (GET /classes/{identifier}).
     *
     * @param identifier the class identifier
     * @return the class
     */
    public ContentClass contentClass(String identifier) {
        return classesApi.getClass(identifier);
    }

    /**
     * The OpenAPI document of the installation (GET /openapi.json): its own classes, for generating a client of them.
     *
     * @return the document as maps and lists
     */
    public Map<String, Object> openApiDocument() {
        return contractApi.getOpenApiDocument();
    }

    // --- asynchronous -----------------------------------------------------------------------------------------

    /**
     * {@link #version()}, asynchronous.
     *
     * @return the version, later
     */
    public CompletableFuture<Version> versionAsync() {
        return contractApi.getVersionAsync();
    }

    /**
     * {@link #content(long)}, asynchronous.
     *
     * @param contentId the content object id
     * @return the content, later
     */
    public CompletableFuture<Content> contentAsync(long contentId) {
        return contentApi.getContentAsync(contentId);
    }

    /**
     * {@link #location(long)}, asynchronous.
     *
     * @param locationId the location (node) id
     * @return the content, later
     */
    public CompletableFuture<Content> locationAsync(long locationId) {
        return contentApi.getLocationAsync(locationId);
    }

    /**
     * {@link #children(long, ListChildrenParams)}, asynchronous.
     *
     * @param locationId the location (node) id
     * @param params the parameters, or {@code null}
     * @return the page, later
     */
    public CompletableFuture<ContentPage> childrenAsync(long locationId, ListChildrenParams params) {
        return contentApi.listChildrenAsync(locationId, params);
    }

    /**
     * {@link #resolve(String)}, asynchronous.
     *
     * @param path the URL alias
     * @return the content, later
     */
    public CompletableFuture<Content> resolveAsync(String path) {
        return contentApi.resolvePathAsync(resolveParams(path));
    }

    /**
     * {@link #search(String, SearchParams)}, asynchronous.
     *
     * @param query the words to search for
     * @param params the parameters, or {@code null}
     * @return the page, later
     */
    public CompletableFuture<ContentPage> searchAsync(String query, SearchParams params) {
        return contentApi.searchAsync(query, params);
    }

    // --- fields -----------------------------------------------------------------------------------------------

    /**
     * A field of a content as one of the value types, e.g. {@code field(content, "intro", RichText.class)} or
     * {@code field(content, "image", Image.class)}. The fields of a content depend on its class; the answer has
     * them as maps, lists, strings and numbers.
     *
     * @param content the content
     * @param identifier the field identifier
     * @param type the value type
     * @param <T> the value type
     * @return the value, or {@code null} when the content has no such field or it is empty
     * @throws IllegalArgumentException when the field does not have the shape of the type
     */
    public <T> T field(Content content, String identifier, Class<T> type) {
        Object value = Objects.requireNonNull(content, "content").fields().get(identifier);
        return value == null ? null : mapper.convertValue(value, type);
    }

    /**
     * A field that is a list of one of the value types (relations, options ...).
     *
     * @param content the content
     * @param identifier the field identifier
     * @param type the type of the items
     * @param <T> the type of the items
     * @return the list, empty when the content has no such field
     */
    public <T> List<T> fieldList(Content content, String identifier, Class<T> type) {
        Object value = Objects.requireNonNull(content, "content").fields().get(identifier);
        if (value == null) {
            return List.of();
        }
        return mapper.convertValue(value, mapper.getTypeFactory().constructCollectionType(List.class, type));
    }

    private static Stream<Content> pages(Function<String, ContentPage> load) {
        Iterator<Content> iterator = new Iterator<>() {
            private Iterator<Content> items;
            private String cursor;
            private boolean done;

            @Override
            public boolean hasNext() {
                while ((items == null || !items.hasNext()) && !done) {
                    ContentPage page = load.apply(cursor);
                    items = page.items().iterator();
                    cursor = page.nextCursor();
                    done = cursor == null || cursor.isEmpty() || page.items().isEmpty();
                }
                return items != null && items.hasNext();
            }

            @Override
            public Content next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                return items.next();
            }
        };
        return StreamSupport.stream(Spliterators.spliteratorUnknownSize(iterator, Spliterator.ORDERED), false);
    }

    /** Builds an {@link ExponentialClient}. */
    public static final class Builder {

        private final String baseUrl;
        private HttpClient httpClient;
        private ObjectMapper mapper;
        private Supplier<String> token;
        private Duration timeout = Duration.ofSeconds(30);
        private Duration connectTimeout = Duration.ofSeconds(10);
        private final Map<String, String> headers = new LinkedHashMap<>();

        private Builder(String baseUrl) {
            String url = Objects.requireNonNull(baseUrl, "baseUrl").trim();
            while (url.endsWith("/")) {
                url = url.substring(0, url.length() - 1);
            }
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                throw new IllegalArgumentException("the API root is an http or https URL: " + baseUrl);
            }
            this.baseUrl = url;
        }

        /**
         * A personal API key ({@code expk_...}) or an OAuth2 access token, sent as {@code Authorization: Bearer}.
         *
         * @param token the token, or {@code null} for anonymous requests
         * @return this builder
         */
        public Builder bearerToken(String token) {
            this.token = token == null ? null : () -> token;
            return this;
        }

        /**
         * A token asked for before each request, for tokens that expire.
         *
         * @param token gives the token, or {@code null} for an anonymous request
         * @return this builder
         */
        public Builder tokenSupplier(Supplier<String> token) {
            this.token = token;
            return this;
        }

        /**
         * The HTTP client of the application (proxy, TLS, executor, HTTP/2 settings).
         *
         * @param httpClient the client
         * @return this builder
         */
        public Builder httpClient(HttpClient httpClient) {
            this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
            return this;
        }

        /**
         * The JSON mapper; start from {@link ExponentialClient#defaultObjectMapper()}.
         *
         * @param mapper the mapper
         * @return this builder
         */
        public Builder objectMapper(ObjectMapper mapper) {
            this.mapper = Objects.requireNonNull(mapper, "mapper");
            return this;
        }

        /**
         * The timeout of each request (default 30 seconds).
         *
         * @param timeout the timeout, or {@code null} for none
         * @return this builder
         */
        public Builder timeout(Duration timeout) {
            this.timeout = timeout;
            return this;
        }

        /**
         * The connect timeout of the client's own HTTP client (default 10 seconds).
         *
         * @param connectTimeout the timeout
         * @return this builder
         */
        public Builder connectTimeout(Duration connectTimeout) {
            this.connectTimeout = Objects.requireNonNull(connectTimeout, "connectTimeout");
            return this;
        }

        /**
         * The User-Agent (default {@code exponentialcms-client-java/<version>}).
         *
         * @param userAgent the value
         * @return this builder
         */
        public Builder userAgent(String userAgent) {
            return header("User-Agent", userAgent);
        }

        /**
         * A header sent with every request.
         *
         * @param name the name
         * @param value the value
         * @return this builder
         */
        public Builder header(String name, String value) {
            headers.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(value, "value"));
            return this;
        }

        /**
         * The client.
         *
         * @return the client
         */
        public ExponentialClient build() {
            return new ExponentialClient(this);
        }
    }
}
