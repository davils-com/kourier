# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 2.2.0 - 2027-01-02

### Added

- **`Mail.render()` returns a mail as an RFC 5322 message,** such as to append a copy of it to the folder of sent mails
  with `ImapMailbox.append`. Blind copies stay out of it.
- **`renderDraft { }` returns an unfinished mail as an RFC 5322 message** for the folder of drafts. It needs no recipient
  and names its blind copies.

### Changed

- kotlinx-datetime 0.9.1, which fixes time zones on Android only.

## 2.1.1 - 2026-12-29

### Changed

- **Kourier builds on Kore 3.5.0, konfetti 2.1.2, kollect 3.1.0, kontinuity 3.1.0, knot 4.0.1, konnect 2.3.0,
  krypt 2.1.1, Kreate 5.12.2 and the pipeline of kotlin-workflow 2.2.0.** The API of Kourier is unchanged.
- The integration tests send to Mailpit 1.35.1.
- A build of main and a release no longer wait for a macOS runner. develop still runs the unit tests on macOS when a
  runner is free.

## 2.1.0 - 2026-12-28

### Added

- **`CredentialsProvider` hands out the credentials of every new session,** set as `credentialsProvider` of
  `smtpClient` and `imapClient` in place of `credentials`. A rotated password or token is used by the next session
  without a new client, also after the server refused the previous one. Setting both is refused with
  `AMBIGUOUS_CREDENTIALS`, and a provider without TLS with `INSECURE_CREDENTIALS`.
- **`timeouts.credentials` limits how long a provider may take,** ten seconds by default. It also covers the token of
  `MailCredentials.OAuth2`.
- **`SmtpClient.connect()` and `ImapClient.connect()` prove that the server can be used:** they open, secure and
  authenticate a new session and have it answer a `NOOP`, without sending a mail, and return an `Outcome` with the
  known failures. They never open more sessions than the pool allows. An implementation of an application that does not
  override `connect` fails; `RecordingSmtpClient` and `InMemoryImapClient` succeed while they are open.
- **`AuthenticationUnavailable` takes `isTransient`** in both clients, true when the credentials could not be fetched.

### Changed

- **The gauges of the pool are written every five seconds and removed when the client closes** or its scope is
  cancelled: `kourier.smtp.sessions.active`, `kourier.smtp.sessions.idle`, `kourier.imap.sessions.active`,
  `kourier.imap.sessions.idle` and `kourier.imap.watches.active`. They were read at every snapshot before.

### Fixed

- **Several clients on one `MeterRegistry` each show their pool.** Only the client created first had these gauges, and
  they stayed after it was closed, so every later client was missing.
- **A client that takes the name of a closed one is shown as open** by `kourier.smtp.state` and `kourier.imap.state`
  instead of closed until it drains.
- **A token of `MailCredentials.OAuth2` that throws, never comes or is blank fails the session** with a transient
  `AuthenticationUnavailable`. What it threw escaped `send` and the operations of the IMAP client before.
- **A connection is closed when its handshake is cancelled** or ends with an unexpected exception. It stayed open
  before, for example when an attempt reached its time limit during the authentication.
- **A mail the server puts off for its recipients or its content no longer opens the circuit breaker.** A reply of the
  4xx class to `RCPT` or `DATA`, such as by greylisting or for a full mailbox, counted against the server, so a few of
  them stopped every other mail. Only a 421, with which the server closes, still counts there.

## 2.0.1 - 2026-12-23

### Changed

- **`kourier-imap` depends on kotlinx-datetime 0.9.0 instead of 0.9.1,** which was published on the day of 2.0.0. A
  build that refuses versions younger than 24 hours, as Kreate does by default, no longer stops at it.

## 2.0.0 - 2026-12-23

Built with Kotlin 2.5.0, Kreate 5.12.0 and Gradle 9.9.4 on Kore 3.4.1, Knot 4.0.0, kollect 3.0.0, konfetti 2.1.1,
kontinuity 3.0.0, krypt 2.0.0, Konnect 2.1.0 and kotlinx-datetime 0.9.1; the pipeline runs kotlin-workflow 2.2.0.

### Changed

- **Breaking: the logging API moved from kheck-api to kore-kheck.** `kourier-core` depends on `com.davils:kore-kheck`
  of Kore 3.4.1 instead of `com.davils:kheck-api` 2.0.0, so `SmtpClientBuilder.logger`, `ImapClientBuilder.logger`,
  the `logger` of their configurations and `LogWriter` take a `com.davils.kore.kheck.Logger`. The records, levels,
  fields and child loggers are those of 1.0.0.
- **Breaking: Kourier builds on the current majors of the Davils libraries,** whose types appear in its API: Kore 3.4.1,
  Knot 4.0.0, kollect 3.0.0, konfetti 2.1.1, kontinuity 3.0.0, krypt 2.0.0 and Konnect 2.1.0. An application moves to
  these versions together with Kourier.
- **`mailTls` names the groups of its key exchange.** krypt 2.0.0 offers only hybrid post-quantum groups by default,
  which TLS 1.2 and many public mail servers do not know. `mailTls` offers `SecP384r1MLKEM1024`, `X25519MLKEM768` and
  `SecP256r1MLKEM768` first, as far as the JDK has them, and X25519, P-256 and P-384 after them, so it still reaches
  these servers. X448 and P-521, which krypt 1 offered as well, are no longer offered.
- **Breaking: `mailTls` takes the trust settings as its own parameter,** `trust`, between `crypto` and `configure`.
  Source code compiles unchanged; a compiled caller is compiled again.
- **The TLS contexts of `TestTls` agree only on a hybrid key exchange,** the default of krypt 2.0.0, so a peer in a test
  must offer one as well.
- **Kourier is compiled with Kotlin 2.5.0 for language and API version 2.5**, so a consumer needs Kotlin 2.5 or newer.
- **Kourier takes part in local development with Kreate 5.12.0.** A build of an upstream Davils library installed with
  `kreateLocalPublish` on the same machine replaces the release; the pipeline runs kotlin-workflow 2.2.0, which
  removes the trust rule for local builds before every CI build.
- **The pipeline checks on Linux, Windows and macOS**: `check` with the integration tests against Mailpit and Dovecot in
  Docker on Linux, the unit tests on Windows and macOS.

### Fixed

- **`mailTls` accepts trust anchors and pins of the caller.** A `trust` block inside the block of `mailTls` was always
  refused, because `mailTls` had declared the trust already. Pass the settings as `mailTls(crypto, trust = { ... })`.

### Migration

- The logging API moved from kheck-api to kore-kheck: replace the dependency `com.davils:kheck-api` with
  `com.davils:kore-kheck` 3.4.1 or later and the imports `com.davils.kheck.api` → `com.davils.kore.kheck`. A logger
  from kheck 3.0.0 or later implements this API.
- A client whose `tls` comes from `mailTls` needs no change. A `TlsContext` the application builds itself with
  `tls(TlsRole.Client, crypto)` offers only hybrid groups since krypt 2.0.0 and fails the handshake with a mail server
  that has none. Build it with `mailTls`, or name the classical groups, which `isTls12Enabled` needs in any case:
  `namedGroups = listOf(NamedGroup.X25519MlKem768, NamedGroup.X25519, NamedGroup.Secp256r1, NamedGroup.Secp384r1)`.
- To refuse servers without a post-quantum key exchange, set `namedGroups = listOf(NamedGroup.X25519MlKem768)` in the
  block of `mailTls`.

## 1.0.0 - 2026-12-04

### Added

- **An SMTP client.** `smtpClient(scope) { }` sends mail through a pool of sessions with STARTTLS or implicit TLS,
  PLAIN, LOGIN and XOAUTH2, SMTPUTF8, pipelining and MIME rendering; `send` returns a typed result and never throws
  for a failure of the delivery.
- **An IMAP client.** `imapClient(scope) { }` lists, creates, renames and deletes mailboxes, searches, reads
  summaries, messages, raw messages and parts, changes flags, copies, moves, appends and expunges, and watches
  mailboxes with IDLE or polling, within limits on what a server may send.
- **A transport that never blocks.** Connections run on the asynchronous sockets of the JDK and TLS on an `SSLEngine`
  of krypt; bytes a server sends before a STARTTLS handshake fail the upgrade.
- **Logging, failures and shutdown in the core.** Clients log through kheck, report unexpected failures to a
  `FailureHandler` of Knot and are drained and closed by `mailClient(...)` in a shutdown plan of Knot or
  `Shutdown.adopt(...)`.
- **Resilience, metrics and events.** A default kontinuity policy of retries, a circuit breaker and a time limit,
  metrics in kollect and events on konfetti.
- **Test support.** `kourier-testing` holds a recording SMTP client, an in-memory IMAP client, test mails and messages
  and a throwaway test PKI.
