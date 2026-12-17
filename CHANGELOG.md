# Changelog

## 0.0.2

- Updated: The client is generated from the kernel's extended contract `share/api/exponential-extended.openapi.json`
  (schema `50720e4973cc`, published by se7enxweb/exponential since `d867300022`), every kernel feature set, instead of the core document (schema
  `da5fb4df49c5`). The scripts take `CONTRACT=core|extended`; this client defaults to extended.
- Added: The operations of the editorial, media and access feature sets (drafts, versions, diff, locks, locations,
  translations, approval, scheduling, preview tokens, uploads, image aliases and focal points, access checks) and every
  other kernel feature set of the extended contract.
- Updated: `GET /resolve` takes `urlAlias`; `path` is deprecated and still accepted.
- Updated: `Content` is one object schema instead of an `allOf`, every cacheable GET takes `If-None-Match`, and eztags
  fields carry `<field>_tags`.
- Added: `scripts/generate.py` generates every operation of the contract, GET, POST, PUT, PATCH and DELETE: a JSON request body is a typed value (`<Operation>Request`, properties that are `null` are not sent) sent as `application/json`, list query parameters are sent comma separated, and `ExponentialClient#apis()` returns the operations of every tag (`apis().editorial()`, `apis().media()` ...).
- Updated: `ExponentialClient#resolve` sends the address as `urlAlias` and as the deprecated `path`, so that older kernels that require `path` still answer.
- Updated: Inline schemas whose name another schema has already are numbered instead of replacing it, enumeration constants and parameter names are unique, and a map with typed values (`additionalProperties`) is a typed `Map`.

## 0.0.1

- Added: The Java client of the content REST API `/api/content/v1`, generated from the kernel's core contract
  (OpenAPI 3.1, schema da5fb4df49c5) by `scripts/generate.py`: immutable value types, enumerations that read newer
  values as `UNKNOWN`, the operations of each tag with a parameter object for the optional parameters, and one
  exception per problem response.
- Added: `ExponentialClient` for Java 11 and later on `java.net.http.HttpClient` and Jackson: synchronous and
  `CompletableFuture` forms of every operation, `allChildren` through the cursors, bearer tokens, conditional
  requests (`ExponentialResponse`, ETag and If-None-Match), schema drift and cache tags, typed RFC 9457 problems
  (`NotFoundException`, `TooManyRequestsException` ...), and the JPMS module `earth.exponential.client`.
- Added: CI validates the contract, checks that the generated client is current, runs JUnit 5 against the JDK's HTTP
  server on Java 11, 17, 21 and 25, checks the module on the module path and the Maven Central bundle; the Contract
  workflow regenerates the client from the kernel's current contract and opens a pull request; the release workflow
  attaches the jars to the GitHub release and publishes them to GitHub Packages and Maven Central.
