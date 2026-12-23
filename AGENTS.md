# AGENTS.md

Binding rules for every agent and every person working in this repository. Kourier is the mail library of Davils:
a pooled, resilient SMTP client and a pooled, resilient IMAP client in Kotlin on the JVM, whose every operation
suspends and never blocks a thread. It is built on Kore, the foundation library of Davils, and follows its rules; it
logs through `kore-kheck`, the logging API of Kore that kheck implements, reports unexpected failures to Knot, shuts
down with Knot, measures with kollect, publishes with konfetti and resists failures with kontinuity. It is published
under the Apache License 2.0 and is built to the standard it is used for, with security first.

## Repository

| Module | Artifact | Purpose |
|---|---|---|
| `kourier-core` | `com.davils:kourier-core` | What every mail client shares: addresses, credentials, content types, the TLS setup, the suspending transport on NIO2 and `SSLEngine`, the life cycle, logging through `kore-kheck`, failure reporting to Knot and the shutdown of clients through Knot |
| `kourier-smtp` | `com.davils:kourier-smtp` | The SMTP client: protocol, authentication, MIME rendering, session pool, resilience, telemetry |
| `kourier-imap` | `com.davils:kourier-imap` | The IMAP client: protocol, authentication, mailboxes, search, fetch, MIME parsing, watches, session pool, resilience, telemetry |
| `kourier-testing` | `com.davils:kourier-testing` | Test support: a recording SMTP client, an in-memory IMAP client, test mails and messages, a throwaway test PKI; never on a production class path |
| `kourier-bom` | `com.davils:kourier-bom` | The bill of materials: one version for every Kourier module |
| `build-logic` | - | One convention plugin per Kreate concern, composed by `kourier.jvm-library` for the modules, `kourier.bom` for the BOM and `kourier.root` for the root project; they hold nothing but `plugins { }` and `kreate { }` |

The root package of a module is `com.davils.kourier.<module without kourier- and without hyphens>`, such as
`com.davils.kourier.core` or `com.davils.kourier.smtp`. Its Java module, named as `Automatic-Module-Name`, has the
same name.

Validation, violations, builders and the `Davils*` annotations come from Kore (`com.davils.kore.core`); Kourier never
builds a second validation layer. Logging, failure reporting and shutdown live in `kourier-core`; there is no
optional module for them.

## Targets

Every module is a plain JVM library, built with `kourier.jvm-library`, because the asynchronous sockets of the JDK and
krypt-tls exist only there. Code lives in `src/main/kotlin`, tests in `src/unitTest/kotlin` and, where they need a real
mail server, in `src/integrationTest/kotlin`, gated on Docker.

## Non-blocking I/O

- **Nothing blocks a thread.** Network I/O runs on `AsynchronousSocketChannel` through `suspendCancellableCoroutine`,
  TLS on an `SSLEngine` of the `TlsContext` of krypt; waiting uses coroutines, `Mutex`, `Semaphore` and flows. No
  `java.net.Socket`, no `InputStream` or `OutputStream` of a socket, no `Thread.sleep`, no `runBlocking`, no
  `synchronized` in main code.
- The only exception is the lookup of host names, which the JDK offers only blocking. It runs in `SocketTransport` on a
  view of `Dispatchers.IO` limited to four threads, and nowhere else.
- CPU bound work, such as rendering or parsing MIME and the delegated tasks of a TLS handshake, runs on the dispatcher
  of the client builder.

## Verify

```bash
./gradlew check
```

Nothing is done until it is green. `check` compiles with warnings as errors (Kotlin with progressive mode and
extra warnings, javac with `-Xlint:all -Werror`), runs Detekt with type resolution, the Kreate rule set and
`allRules`, both test modules, Kover verification at 97 % of lines, branches and instructions, the API and semver
check, the license header check, the changelog check, every Trivy scan and the Kreate assurance gate, which blocks
on every finding. The gate reads OSV.dev and deps.dev and Trivy downloads its database, so `check` needs the
network. The build runs on JDK 25; `gradle/gradle-daemon-jvm.properties` pins the daemon to it and toolchains are
never downloaded. `./gradlew integrationTest` needs Docker for Mailpit and Dovecot; without Docker the integration
tests are skipped.

## Code rules

Enforced by Detekt with the Kreate rule set, the `libraries` rule set, `allRules` and warnings as errors, without
a baseline. Build scripts and `build-logic` follow the same rules, although Detekt does not analyse them.

- **License header first.** Every `.kt`, `.kts`, `.java`, `.properties` and YAML file starts with the Apache 2.0
  header, byte for byte as in the existing files; only the files Gradle generates in `gradle/` are exempt.
  `kreateLicenseHeaderCheck` and Detekt enforce it.
- **No comments.** No `//`, no `/* */` other than the license header, in Kotlin and build scripts alike. Names, types and tests carry the intent.
- **KDoc on public API only**, with `@param`, `@return`, `@throws` and `@since`, and never on internal or private
  declarations; protected members of public open or abstract classes are API and get KDoc. A new declaration gets
  the version it first ships in; existing `@since` values never change. KDoc states what a caller must know:
  behaviour on invalid input, the limits that apply, thread safety and every security consideration.
- **No `else`.** Return early; a `when` over a sealed type or an enum is exhaustive without `else ->`.
- **At most two chained calls.** Name intermediate results and computed conditions.
- **One top-level type per file**, named after it; a file of functions is named after its role.
- **No package for a single file.** A subpackage holds at least two files. A file that would stand alone in a
  package lives in the parent package instead, and when a subpackage shrinks to one file, that file moves up and the
  subpackage goes away. Exceptions are the root package of a module and an `internal` package, which may hold a
  single file.
- **No `!!`, no `lateinit`.** Model absence as a type or return early.
- **Explicit API.** Everything is `internal` unless a consumer needs it.
- **Names.** No type, file, function or property carries the name of the library as a prefix: `SemanticVersion`,
  never `KourierSemanticVersion`. The package says where a declaration comes from. Where a name meets a type of the same
  name, the foreign type is imported with an alias, such as `import kotlin.uuid.Uuid as KotlinUuid`, and a KDoc link
  names it in full. The only prefix is `Davils` on the annotations shared by every Davils library
  (`DavilsInternal`, `DavilsExperimental`, `DavilsDsl`, `DavilsGenerated`, `DavilsPlatformBinding`). The ids of the
  Gradle plugins in `build-logic` keep their `kourier.` prefix.
- **`@DavilsInternal`** marks API shared between Davils libraries that consumers must not use; it fails the build of
  every caller that does not opt in. **`@DavilsExperimental`** marks API that may still change.
- **Immutable values.** Public types are immutable; public collections are built with `immutableList()`,
  `buildList` and the like, never stored from `toList()` or `+`, so a cast cannot change them.
- **No public `data class`.** It freezes `copy` and `componentN` into the binary API. Write a regular class with
  `equals`, `hashCode` and `toString`; `value class` stays allowed.
- **Explicit return types** on public functions with an expression body or a result; a block body that returns
  nothing omits `: Unit`, which the compiler rejects as redundant.
- **Kotlin first**, Java only where Kotlin offers no equivalent. Atomics come from `kotlin.concurrent.atomics`, through
  a local `@OptIn(ExperimentalAtomicApi::class)`.
  Experimental Kotlin API is allowed only through a local `@OptIn` and never appears in a public signature.
- **Nothing global.** No mutable singletons, no static configuration, no threads or timers of the library's own.
  Detekt does not enforce this rule; reviews do.

## Security rules

Every byte a mail server sends may come from an attacker, and so may every value of a mail an application hands in.
Kourier is built so that a mistake fails closed.

- **Limits before work.** Every read is bounded: the length of a line, the size of a literal, the number and depth
  of MIME parts and body structures. What exceeds a limit is refused, never truncated silently.
- **Never echo input.** A message, a reason, a log record or an event says what is wrong in constant text and never
  quotes what a server sent or a value of a mail. No mail content, no header value and no secret is ever logged.
- **No injection.** Values that reach a command or a header are checked for line breaks and NUL characters and sent
  as quoted strings or literals; bytes a server sends before a STARTTLS handshake fail the upgrade.
- **TLS by default.** Credentials are never sent without TLS, host names are always verified, and a connection without
  encryption is a warning of the configuration. `mailTls` names its groups itself: the hybrid post-quantum groups first,
  then X25519, P-256 and P-384 for public mail servers and TLS 1.2. The classical groups never move ahead of the hybrid
  ones.
- **Never repeat an unknown write.** A change whose outcome is unknown because the connection broke is reported as
  ambiguous and never retried.
- **Secure randomness only.** No `java.util.Random`, `kotlin.random.Random` or `ThreadLocalRandom`; message ids and
  boundaries come from the `Entropy` of Kore.
- **Every sink has an injection test.** Every parser is tested with hostile input.

## Tests

- Kotest `FunSpec` only, Kotest assertions only, no mocking library; fakes come from `kourier-testing` or a `fixture`.
- One `context` per behaviour or function; test names read as sentences.
- Tests live in `src/unitTest/kotlin` in the package of the code they test. A fixture lives in the `fixture` folder
  of the only subpackage that uses it, or in the shared `fixture` folder of the area; a lone fixture lives next to the
  tests that use it. Tests that need a real mail server live in `src/integrationTest/kotlin` and run Mailpit and
  Dovecot with Testcontainers, pinned by digest. `src/test` is rejected by the build.
- Property tests with adversarial generators for every parser and every security invariant.
- Every change ships with its tests; a fixed weakness ships with a test that would have caught it.

## Build

- Every module applies exactly one plugin, `id("kourier.jvm-library")` or `id("kourier.bom")`, and declares nothing but its description and its
  dependencies, through `api` and `implementation`. Detekt, Kover, Kotest, Trivy, the compiler and publishing are configured only in
  `build-logic`, through Kreate.
- `build-logic` holds no Kotlin classes, no tasks of its own and no Gradle API calls beyond reading the version
  catalog. What Kreate cannot express yet is added to Kreate, never programmed here.
- Every plugin in `build-logic` configures one Kreate concern and applies `kourier.base`:

  | Plugin | Configures |
  |---|---|
  | `kourier.base` | The Kreate plugin, the group and the version |
  | `kourier.dependency-locking` | Strict locking of every configuration |
  | `kourier.git-hooks` | The Git hooks |
  | `kourier.trivy` | Every Trivy scan |
  | `kourier.assurance` | The assurance gate and its `ignore` rules |
  | `kourier.platform` | The JDK, the Kotlin compiler, the targets and the Java module name |
  | `kourier.testing` | Kotest and the test suites |
  | `kourier.integration-testing` | The integration test suite of the JVM modules |
  | `kourier.detekt` | Detekt and its reports |
  | `kourier.coverage` | Kover and its verification |
  | `kourier.api-validation` | The API dump and the semver check |
  | `kourier.docs` | Dokka |
  | `kourier.publish` | The POM, the release guard and the Davils repository |
  | `kourier.archives` | The legal files and the manifest of every archive |
  | `kourier.tool-classpaths` | The version floors on the class paths of the build tools and the replacement of lz4-java on those of Detekt |
  | `kourier.changelog` | The changelog check |
  | `kourier.license-header` | The license header check |
  | `kourier.standards` | The review of the RFCs Kourier implements, recorded in `standards.lock` |

  `kourier.jvm-library` composes them for a module, adding only the class paths the assurance gate reads,
  `kourier.bom` composes the BOM and `kourier.root` composes them for the root project. A new concern gets a plugin of its own, never a block in a
  composing plugin.
- Dependencies are declared in `gradle/libs.versions.toml`. Libraries of JetBrains and of Davils (Kore, kheck, Knot,
  kollect, konfetti, kontinuity, krypt, Konnect) may be added when they are needed; every other dependency needs the
  approval of a maintainer. Logging (kore-kheck), failure reporting (knot-failure) and shutdown (knot-shutdown) are
  direct dependencies of `kourier-core`, never optional modules. The Davils libraries share one Kore: their versions
  are chosen so that they resolve to the same Kore.
- Only `repo.davils.com` serves `com.davils` and its subgroups, through `exclusiveContent`. Everything else comes
  from Maven Central, except the Gradle plugins `kotlin-dsl`, `kotlinx-benchmark-plugin` and
  `kotest-framework-plugin-gradle`, which only the Gradle Plugin Portal has. Nothing is ever resolved from
  `mavenLocal()`; a local build installed by `kreateLocalPublish` comes only through the repository the Kreate
  settings plugin declares, and only while local mode is on, never in CI.
- After a dependency changes, refresh the locks and the verification metadata and review what changed:

  ```bash
  ./gradlew kreateResolveAndLockAll :build-logic:dependencies --write-locks --no-configuration-cache
  ```

  ```bash
  ./gradlew --write-verification-metadata pgp,sha256 --export-keys --no-configuration-cache check
  ```

- Kourier builds only with released versions of Kreate and Kore. `gradle/verification-metadata.xml` trusts `com.davils` artifacts
  only by the signature of the Davils release key `36F578E8AD2D4391E0FA6C18154C625FAD370063`; a snapshot of Kreate or Kore is
  never put into the catalog. The one exception for unsigned builds is the exact trust rule of Kreate for
  `-local-SNAPSHOT` builds, which the pipeline removes before every CI build; no other trust rule for unsigned or
  snapshot artifacts is ever added.
- A finding of the assurance gate that is a known, harmless property of a dependency gets an `ignore` rule in
  `build-logic/src/main/kotlin/kourier.assurance.gradle.kts`, with a reason, the exact module and an expiry date no more
  than six months ahead. CRITICAL and HIGH findings can never be ignored.
- The pipeline runs kotlin-workflow, pinned to a released commit. `.github/kotlin-workflow.yml` runs `check` with Docker
  on Linux and only `unitTest` on Windows and macOS, so a unit test never needs Docker or depends on the host.

## Public API

The `api/*.api` dumps are the contract. `kreateApiCheck` fails on every unrecorded change and
`kreateApiSemverCheck` on a version that does not match it. A deliberate change is recorded with
`./gradlew kreateApiDump` and gets a `CHANGELOG.md` entry. A breaking change needs a major version and a commit
marked as breaking. Deprecate before removing: `@Deprecated` with a `ReplaceWith`, for at least one minor release.

## Releases

The version lives in `gradle.properties` and nowhere else; `kreateReleaseGuard`, which runs before every publication,
refuses a build whose resolved version differs from it, so no environment variable can change what is published. Every build without a release tag is a
`-SNAPSHOT`. A release is a tag without a `v`, such as `1.0.0`, that equals that version, sits on a commit of `main`
and is built without any snapshot tooling; the guard refuses every other combination before anything is published.
Snapshots go to `https://repo.davils.com/snapshots`, releases to `https://repo.davils.com/releases`, and never to
Maven Central. The pipeline publishes with
`publishAllPublicationsToDavilsRepository` and `--no-configuration-cache`, with the credentials in `DAVILS_MAVEN_NAME`
and `DAVILS_MAVEN_SECRET`, as kotlin-workflow hands them to Gradle, and the signing key in `ORG_GRADLE_PROJECT_signingInMemoryKey`, `…KeyId` and `…KeyPassword`;
a release without a signing key fails.

## Git

Work on `develop`, release from `main`. Conventional Commits in English with the module as scope, such as
`feat(core): ...`, `fix(imap): ...` or `test(testing): ...`. Small commits, one concern each. Commit only when asked. No
`Co-Authored-By` trailer and no other attribution to tools or AI assistants.
