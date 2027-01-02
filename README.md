# Kourier

Kourier is the mail library of Davils: a pooled, resilient SMTP client to send mail and a pooled, resilient IMAP
client to read, search, change and watch mailboxes, in Kotlin on the JVM. Every operation suspends and no thread ever
waits for the network: connections run on the asynchronous sockets of the JDK and TLS on an `SSLEngine` of
[krypt](https://github.com/davils-com/krypt). It is built on [Kore](https://github.com/davils-com/kore) and published
under the [Apache License 2.0](LICENSE).

| Module | Artifact | What it holds |
|---|---|---|
| `kourier-core` | `com.davils:kourier-core` | Addresses, credentials, content types, the TLS setup of mail clients, the suspending transport, logging through `kore-kheck`, failure reporting and the graceful shutdown of mail clients through Knot |
| `kourier-smtp` | `com.davils:kourier-smtp` | The SMTP client: STARTTLS and implicit TLS, PLAIN, LOGIN and XOAUTH2, SMTPUTF8, MIME rendering, a session pool, retries, a circuit breaker and a time limit |
| `kourier-imap` | `com.davils:kourier-imap` | The IMAP client: mailboxes, search, summaries, MIME parsing, flags, copy, move, append, expunge and watches with IDLE or polling |
| `kourier-testing` | `com.davils:kourier-testing` | A recording SMTP client, an in-memory IMAP client, test mails and messages and a throwaway test PKI; keep it out of production class paths |
| `kourier-bom` | `com.davils:kourier-bom` | One version for every Kourier module |

Kourier logs through `com.davils:kore-kheck`, the logging API of [Kore](https://github.com/davils-com/kore) that
[kheck](https://github.com/davils-com/kheck) implements, reports unexpected failures to the failure handler of
[Knot](https://github.com/davils-com/knot) and drains and closes its clients in the coordinated shutdown of Knot, all
in `kourier-core` without optional modules. Metrics go to [kollect](https://github.com/davils-com/kollect), events to
[konfetti](https://github.com/davils-com/konfetti) and resilience comes from
[kontinuity](https://github.com/davils-com/kontinuity). Kourier is written for Kotlin 2.5 or newer and requires JDK 25.

## Installation

Kourier is published to the Davils repository, not to Maven Central. Declare it for the `com.davils` group only:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven("https://repo.davils.com/releases") }
            filter { includeGroupAndSubgroups("com.davils") }
        }
        mavenCentral()
    }
}
```

```kotlin
// build.gradle.kts
dependencies {
    implementation(platform("com.davils:kourier-bom:2.2.0"))
    implementation("com.davils:kourier-smtp")
    implementation("com.davils:kourier-imap")
    testImplementation("com.davils:kourier-testing")
}
```

## Sending mail

```kotlin
val client = smtpClient(scope) {
    server {
        host = "smtp.example.com"
        tls = mailTls(Crypto())
    }
    credentials = MailCredentials.Password("jane", SecretText.of(password))
    logger = logging.logger("mail")
}

val result = client.send(
    mail {
        from("jane@example.com", "Jane Doe")
        to("ops@example.com")
        subject = "Nightly report"
        text = "All systems are green."
        attach("report.pdf", report, ContentType.PDF)
    },
)
```

`send` never throws for a failure of the delivery: it returns `Delivered`, `Rejected` (permanent, never retried),
`Failed` (transient, after every attempt), `Refused` (by the resilience policy) or `Closed`. The default policy makes
four attempts with exponential backoff, opens a circuit breaker on repeated transient failures and limits each attempt
to `timeouts.attempt`; `resilience = ...` replaces it with a kontinuity `Policy` of your own. A mail the server puts off
for its recipients or its content, such as by greylisting, is retried and leaves the circuit breaker alone.

`mailTls` trusts the certificate authorities of the system and accepts TLS 1.2 and 1.3; the host name is always
verified. It prefers the hybrid post-quantum key exchanges and falls back to X25519, P-256 and P-384, because TLS 1.2
and many public mail servers know nothing else. To refuse such a server, offer the hybrid groups only:

```kotlin
tls = mailTls(Crypto()) { namedGroups = listOf(NamedGroup.X25519MlKem768) }
```

A mail server with a certificate of a private authority needs its anchor; without the authorities of the system, set
`isSystemIncluded` to false as well:

```kotlin
tls = mailTls(Crypto(), trust = { anchors = listOf(TrustAnchor.of(root)) })
```

A `TlsContext` built with `tls(TlsRole.Client, crypto)` of krypt offers only hybrid groups unless it names others, so it
reaches a server without them only with classical `namedGroups`.

### Rotating passwords and certificates

A `credentialsProvider` takes the place of `credentials`. It is asked each time a session authenticates, so a rotated
password or token is used without a new client, also after the server refused the previous one:

```kotlin
credentialsProvider = CredentialsProvider {
    MailCredentials.Password("jane", vault.secret("smtp"))
}
```

The provider may suspend for `timeouts.credentials`, ten seconds by default, and must not block. When it throws, takes
too long or hands out a blank secret, the session fails with a transient `AuthenticationUnavailable`, which is retried
and leaves the circuit breaker alone. A login the server refuses is permanent and not repeated by itself; the next
delivery asks the provider again.

Certificates and trust anchors are rotated in the `TlsContext` itself: `tls.rotate(...)` of krypt applies to every new
connection. In both cases a pooled session keeps what it was opened with, at most for `pool.maxLifetime`. A watch of
the IMAP client keeps its session as long as the connection lasts and ends with `Stopped` when a login is refused.

### Checking the connection

`connect()` opens a new session, secures and authenticates it and has it answer a `NOOP`, without sending a mail. It is
one attempt outside the resilience policy, never exceeds the pool and never throws for a failure of the server:

```kotlin
when (val outcome = client.connect()) {
    is Outcome.Success -> println("ready")
    is Outcome.Failure -> println(outcome.failure.kind)
}
```

The IMAP client offers both as well.

Credentials are never sent without TLS, and no mail content, header value or secret is ever logged.

## Reading mail

```kotlin
val client = imapClient(scope) {
    server {
        host = "imap.example.com"
        tls = mailTls(Crypto())
    }
    credentials = MailCredentials.Password("jane", SecretText.of(password))
}

val inbox = client.mailbox(ImapMailboxName.INBOX)
val unseen = inbox.search { unseen(); since(LocalDate(2026, 12, 1)) }.valueOrNull
inbox.watch().collect { change -> println(change) }
```

Every operation returns an `ImapResult`. A write whose outcome is unknown because the connection broke is reported as
`Ambiguous` and never repeated. The limits of the client bound what a server may send: the size of a literal, the
length of a line and the number and depth of MIME parts.

## Logging, failures and shutdown

```kotlin
smtpClient(scope) {
    server { host = "smtp.example.com"; tls = mailTls(crypto) }
    logger = logging.logger("mail")      // kheck
    failures = failureHandler            // knot-failure
    shutdown = applicationShutdown       // knot-shutdown: drained in Drain, closed in Release
    meters = meterRegistry               // kollect
    events = eventBus                    // konfetti
}
```

Several clients can share a `MeterRegistry` when each has a `name` of its own, which is the `client` label of every
meter. The gauges of the pool are written every five seconds and removed when the client closes.

A client can also be added to a shutdown plan with `mailClient(client)` or to a running shutdown with
`shutdown.adopt(client)`.

## Building

```bash
./gradlew check
```

It needs JDK 25 and network access. `./gradlew integrationTest` starts Mailpit and Dovecot with Testcontainers and
needs Docker. The rules for code, tests and the build are in [AGENTS.md](AGENTS.md), how a change gets in is in
[CONTRIBUTING.md](CONTRIBUTING.md), and how to report a vulnerability is in [SECURITY.md](SECURITY.md).
