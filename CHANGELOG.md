# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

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
