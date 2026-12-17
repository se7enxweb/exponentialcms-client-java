// SPDX-License-Identifier: MIT OR LGPL-2.1-or-later OR GPL-2.0-or-later
package earth.exponential.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import earth.exponential.client.api.Contract;
import earth.exponential.client.error.ForbiddenException;
import earth.exponential.client.api.GetContentParams;
import earth.exponential.client.api.ListChildrenParams;
import earth.exponential.client.api.SearchParams;
import earth.exponential.client.error.NotFoundException;
import earth.exponential.client.error.TooManyRequestsException;
import earth.exponential.client.error.UnauthorizedException;
import earth.exponential.client.model.AccessChecks;
import earth.exponential.client.model.Content;
import earth.exponential.client.model.EditorialApprovalCommentRequest;
import earth.exponential.client.model.EditorialInboxItem;
import earth.exponential.client.model.ContentPage;
import earth.exponential.client.model.Order;
import earth.exponential.client.model.ProblemCode;
import earth.exponential.client.model.RichText;
import earth.exponential.client.model.Sort;
import earth.exponential.client.model.Version;
import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ExponentialClientTest {

    private MockServer server;
    private ExponentialClient client;

    @BeforeEach
    void start() throws IOException {
        server = new MockServer();
        client = ExponentialClient.create(server.baseUrl() + "/");
    }

    @AfterEach
    void stop() {
        server.close();
    }

    @Test
    void readsTheVersion() {
        server.json("/version", "version.json");
        Version version = client.version();
        assertEquals(1, version.api());
        assertEquals("6.0.15stable", version.kernel());
        assertTrue(version.graphql().enabled());
        assertEquals(List.of(1L), version.apiVersions());
        MockServer.Recorded request = server.requests.get(0);
        assertEquals("GET", request.method);
        assertTrue(request.header("Accept").startsWith("application/json"));
        assertEquals("exponentialcms-client-java/" + Contract.CLIENT_VERSION, request.header("User-Agent"));
        assertNull(request.header("Authorization"));
    }

    @Test
    void readsAContentWithUnknownPropertiesAndFields() {
        server.json("/content/57", "content.json");
        Content content = client.content(57);
        assertEquals(57, content.id());
        assertEquals("About us", content.name());
        assertEquals(List.of("eng-GB", "ger-DE"), content.languages());
        assertEquals(OffsetDateTime.of(2026, 11, 2, 10, 15, 0, 0, ZoneOffset.UTC), content.published());
        assertEquals(Long.valueOf(14), content.ownerId());
        assertNotNull(content.location());
        assertEquals(2, content.location().depth());
        assertEquals("/1/2/59/", content.location().pathString());
        assertEquals("About us", content.fields().get("title"));
        assertEquals(List.of("company", "team"), content.fields().get("tags"));
        assertNull(content.fields().get("image"));
        RichText intro = client.field(content, "intro", RichText.class);
        assertEquals("Who we are.", intro.text());
        assertNull(intro.xml());
        assertTrue(intro.links().isEmpty());
        assertNull(client.field(content, "image", RichText.class));
        assertThrows(UnsupportedOperationException.class, () -> content.languages().add("fre-FR"));
    }

    @Test
    void sendsTheParametersOfAPage() {
        server.json("/locations/2/children?lang=eng-GB&limit=10&sort=PUBLISHED&order=DESC&class=article%2Cfolder&depth=2",
                "children.json");
        ContentPage page = client.children(2, new ListChildrenParams()
                .lang("eng-GB").limit(10).sort(Sort.PUBLISHED).order(Order.DESC).classes("article,folder").depth(2));
        assertEquals(3, page.total());
        assertEquals("bG9jOjU5", page.nextCursor());
        assertNull(page.links().prev());
        assertNull(page.items().get(0).location());
        assertNull(page.items().get(0).published());
    }

    @Test
    void followsTheCursors() {
        server.json("/locations/2/children?limit=1&offset=0", "children.json");
        server.json("/locations/2/children?limit=1&cursor=bG9jOjU5", "children-last.json");
        List<String> names = client.allChildren(2, new ListChildrenParams().limit(1).offset(0))
                .map(Content::name).collect(Collectors.toList());
        assertEquals(List.of("About us", "Team", "Jobs"), names);
        assertEquals(2, server.requests.size());
    }

    @Test
    void encodesThePathAndTheQuery() {
        server.json("/resolve?urlAlias=%2FAbout%20us&path=%2FAbout%20us", "content.json");
        server.json("/content/remote/a%2Fb%20c", "content.json");
        server.json("/search?q=team%20work&class=article&parentLocationId=2", "children.json");
        assertEquals(57, client.resolve("/About us").id());
        assertEquals(57, client.contentByRemoteId("a/b c").id());
        assertEquals(3, client.search("team work", new SearchParams().classes("article").parentLocationId(2)).total());
    }

    @Test
    void resolvesAsynchronouslyWithBothParameters() throws Exception {
        server.json("/resolve?urlAlias=%2F&path=%2F", "content.json");
        assertEquals(57, client.resolveAsync("/").get().id());
        assertEquals("GET", server.requests.get(0).method);
    }

    @Test
    void postsATypedJsonBody() {
        server.answer("/editorial/approvals/12/comments", 200, "application/json", "{\"id\":12}", Map.of());
        EditorialInboxItem item = client.apis().editorial()
                .editorialApprovalComment(12, new EditorialApprovalCommentRequest("Looks \"good\""));
        assertNotNull(item);
        MockServer.Recorded request = server.requests.get(0);
        assertEquals("POST", request.method);
        assertEquals("application/json", request.header("Content-Type"));
        assertEquals("{\"text\":\"Looks \\\"good\\\"\"}", request.body);
    }

    @Test
    void anOptionalBodyLeftOutSendsNone() {
        server.answer("/editorial/approvals/12/approve", 200, "application/json", "{\"id\":12}", Map.of());
        client.apis().editorial().editorialApprovalApprove(12, null);
        MockServer.Recorded request = server.requests.get(0);
        assertEquals("POST", request.method);
        assertNull(request.header("Content-Type"));
        assertEquals("", request.body);
    }

    @Test
    void aForbiddenPostIsATypedProblem() {
        server.answer("/editorial/approvals/12/comments", 403, "application/problem+json",
                "{\"type\":\"about:blank\",\"title\":\"Forbidden\",\"status\":403,\"code\":\"forbidden\","
                        + "\"detail\":\"Not a participant.\",\"requestId\":\"req-1\"}", Map.of());
        ForbiddenException e = assertThrows(ForbiddenException.class, () -> client.apis().editorial()
                .editorialApprovalComment(12, new EditorialApprovalCommentRequest("x")));
        assertEquals(403, e.status());
        assertEquals(ProblemCode.FORBIDDEN, e.problemCode());
        assertEquals("Not a participant.", e.detail());
        assertEquals("req-1", e.requestId());
    }

    @Test
    void sendsAListParameterCommaSeparated() {
        server.answer("/access/check?functions=content%2Fread%2Ccontent%2Fedit", 200, "application/json", "{}", Map.of());
        AccessChecks checks = client.apis().access().accessCheck(List.of("content/read", "content/edit"));
        assertNotNull(checks);
        assertEquals("GET", server.requests.get(0).method);
    }

    @Test
    void notFoundIsATypedProblem() {
        server.answer("/content/999", 404, "application/problem+json", MockServer.fixture("not-found.json"), Map.of());
        NotFoundException e = assertThrows(NotFoundException.class, () -> client.content(999));
        assertEquals(404, e.status());
        assertEquals(ProblemCode.NOT_FOUND, e.problemCode());
        assertEquals("req-4711", e.requestId());
        assertEquals("No content with the id 999.", e.detail());
        assertTrue(e.getMessage().startsWith("404 Not found (not_found)"));
        assertInstanceOf(ExponentialProblemException.class, e);
    }

    @Test
    void rateLimitedCarriesRetryAfter() {
        server.answer("/version", 429, "application/problem+json",
                "{\"type\":\"about:blank\",\"title\":\"Too many requests\",\"status\":429,\"code\":\"rate_limited\"}",
                Map.of("Retry-After", "30"));
        TooManyRequestsException e = assertThrows(TooManyRequestsException.class, () -> client.version());
        assertEquals(Duration.ofSeconds(30), e.retryAfter().orElseThrow());
        assertEquals(ProblemCode.RATE_LIMITED, e.problemCode());
    }

    @Test
    void aProblemCodeNewerThanTheClientIsUnknown() {
        server.answer("/version", 401, "application/problem+json",
                "{\"type\":\"about:blank\",\"title\":\"Expired\",\"status\":401,\"code\":\"token_expired\"}", Map.of());
        UnauthorizedException e = assertThrows(UnauthorizedException.class, () -> client.version());
        assertEquals(ProblemCode.UNKNOWN, e.problemCode());
    }

    @Test
    void anAnswerThatIsNotAProblemIsStillAnException() {
        server.answer("/version", 502, "text/html", "<html>Bad gateway</html>", Map.of());
        ExponentialProblemException e = assertThrows(ExponentialProblemException.class, () -> client.version());
        assertEquals(502, e.status());
        assertNull(e.problem());
        assertEquals("<html>Bad gateway</html>", e.body());
    }

    @Test
    void conditionalRequests() {
        server.answer("/content/57", 304, null, null, Map.of("ETag", "\"v1\""));
        ExponentialResponse<Content> response = client.contentIfChanged(57, "\"v1\"");
        assertTrue(response.notModified());
        assertNull(response.body());
        assertThrows(IllegalStateException.class, response::require);
        assertEquals("\"v1\"", server.requests.get(0).header("If-None-Match"));
        assertNull(client.content(57, new GetContentParams().ifNoneMatch("\"v1\"")));
    }

    @Test
    void theAnswerHeaders() {
        server.json("/content/57", "content.json", Map.of("ETag", "\"v2\"", "X-Exponential-Schema", "000000000000",
                "X-Exponential-Cache-Tags", "c57 l59 s1"));
        ExponentialResponse<Content> response = client.contentApi().getContentWithResponse(57, null);
        assertEquals(200, response.statusCode());
        assertEquals("\"v2\"", response.etag());
        assertEquals("000000000000", response.schemaHash());
        assertTrue(response.schemaDrift());
        assertEquals(List.of("c57", "l59", "s1"), response.cacheTags());
        assertEquals(57, response.require().id());
    }

    @Test
    void sendsTheToken() {
        server.json("/version", "version.json");
        ExponentialClient authorized = ExponentialClient.builder(server.baseUrl()).bearerToken("expk_test")
                .userAgent("test/1").build();
        authorized.version();
        assertEquals("Bearer expk_test", server.requests.get(0).header("Authorization"));
        assertEquals("test/1", server.requests.get(0).header("User-Agent"));
    }

    @Test
    void asynchronous() throws Exception {
        server.json("/content/57", "content.json");
        server.answer("/content/999", 404, "application/problem+json", MockServer.fixture("not-found.json"), Map.of());
        assertEquals("About us", client.contentAsync(57).get().name());
        CompletionException e = assertThrows(CompletionException.class, () -> client.contentAsync(999).join());
        assertInstanceOf(NotFoundException.class, e.getCause());
    }

    @Test
    void aServerThatCannotBeReached() throws IOException {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        ExponentialClient offline = ExponentialClient.builder("http://127.0.0.1:" + port + "/api/content/v1")
                .timeout(Duration.ofSeconds(5)).build();
        ExponentialApiException e = assertThrows(ExponentialApiException.class, offline::version);
        assertFalse(e instanceof ExponentialProblemException);
        CompletionException async = assertThrows(CompletionException.class, () -> offline.versionAsync().join());
        assertInstanceOf(ExponentialApiException.class, async.getCause());
    }

    @Test
    void theContract() {
        assertEquals(12, ExponentialClient.schemaHash().length());
        assertThrows(IllegalArgumentException.class, () -> ExponentialClient.create("ftp://example.com"));
    }
}
