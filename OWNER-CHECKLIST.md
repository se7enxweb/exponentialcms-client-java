# Owner checklist: Maven Central for earth.exponential:exponentialcms-client-java

The release workflow (`.github/workflows/release.yml`) turns every tag `v<version>` into a GitHub release (jars
attached), the same version in GitHub Packages (with the workflow's own token) and, through the Central Portal, on
Maven Central. The state (2026-12-16):

| Step | State |
|---|---|
| 1. Central Portal account and user token | done (the account of the Kotlin client); the token is in the repository secrets |
| 2. Namespace `earth.exponential` verified | done |
| 3. Signing key | done: the release signing key of the Kotlin client, fingerprint `450D25211CF4582B074298EA1D8B0535E057EE06` |
| 4. Repository secrets | done: `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `SIGNING_KEY`, `SIGNING_KEY_PASSWORD` |
| 5. Variable `MAVEN_CENTRAL_NAMESPACE_VERIFIED=true` | done |

Nothing is left for the owner. Every tag `v<version>` is published by itself; the Maven Central job never uploads a
version that is on Maven Central already, and a published version is never changed.

## How the secrets were set

The four secrets were set from the root-only files on cluster, piped into `gh secret set` so that no value was
printed or written anywhere else:

| Secret | From |
|---|---|
| `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD` | `/root/.config/maven-central/exponential-user-token.properties` (`username`, `password`) |
| `SIGNING_KEY` | `/root/.config/maven-central/signing-key-private.asc` |
| `SIGNING_KEY_PASSWORD` | `/root/.config/maven-central/signing-key-passphrase` |

When the user token is renewed (Central Portal, **Account**, **Generate User Token**), set the two token secrets
again the same way.

## Publishing a version again

Actions, **Release**, **Run workflow**, with the existing tag (for a run that failed before Maven Central, for
example). The GitHub job sees the release and the package exist and leaves them unchanged; the Maven Central job
uploads, signs and publishes the version (`mvn -P sign,central deploy`, waiting until it is published). A version
shows on <https://central.sonatype.com/artifact/earth.exponential/exponentialcms-client-java> after the portal's
validation, and in `repo1.maven.org` some minutes later.
