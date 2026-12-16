# Changelog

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
