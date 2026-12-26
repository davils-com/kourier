# Security Policy

## Supported Versions

Security fixes are released for the latest minor version of the current major release.

| Version | Supported |
|---------|-----------|
| 2.1.x   | Yes       |
| < 2.1   | No        |

## Reporting a Vulnerability

**Do not open a public issue for a security problem.**

Report it privately through GitHub's
[private vulnerability reporting](https://github.com/davils-com/kourier/security/advisories/new),
or by email to development@davils.com.

Please include:

- the affected Kourier version, module and JDK,
- a description of the impact — what an attacker gains,
- the steps to reproduce it, ideally as a minimal Kotlin snippet or test,
- any mitigation you are already aware of.

We acknowledge a report within three working days and agree on a disclosure date with you.

## Scope

Kourier is a library: it runs with the privileges of the application that uses it. It treats every byte a mail server
sends as untrusted, and every value of a mail, such as addresses, header values and file names, as untrusted input.

The following are **in scope**:

- a server response that makes Kourier use unbounded memory or CPU, or crash with an unexpected exception,
- input that injects SMTP or IMAP commands, MIME headers or line breaks into what Kourier sends,
- bytes injected before a STARTTLS handshake that reach the protected session,
- credentials, tokens, mail content or header values that reach a log, an event, a metric or a `toString`,
- credentials sent over a connection without TLS, or a TLS connection whose host name is not verified,
- a write that is repeated although its outcome was unknown.

The following are **not** vulnerabilities in Kourier:

- a vulnerability in the JDK, Kotlin, kotlinx, krypt or another Davils library — report those to the project,
- a server that the application trusts with `MailSecurity.None`, which is meant for local test servers only,
- the trust decisions of a `TlsContext` the application configures itself,
- `kourier-testing` on a production class path; its PKI and values are throwaway by design.

## Known Limitations

- The lookup of host names uses the blocking resolver of the JDK, on a view of `Dispatchers.IO` limited to four threads.
- `mailTls` offers TLS 1.2 and the classical groups X25519, P-256 and P-384 after the hybrid post-quantum ones, so that
  it reaches public mail servers. Whoever records a session with a server that knows no hybrid group could decrypt it
  with a quantum computer later. Set `namedGroups` to the hybrid groups to refuse such servers.
- A session that is already authenticated is not authenticated again. After a password, a token or the material of a
  `TlsContext` was rotated, a pooled session keeps what it was opened with until it is closed, at the latest after
  `pool.maxLifetime` once it is idle. A watch of `kourier-imap` holds its session as long as the connection lasts, so
  collect it again to authenticate it with the new secret.
- What a `CredentialsProvider` throws is contained and not logged, because its message could quote the secret. The
  provider reports its own failures if they are to be seen.
- Kourier does not sign or encrypt mail with S/MIME or OpenPGP.

## Verifying a Release

Releases are published to `https://repo.davils.com/releases` and signed with the release key of Davils. A release also
carries a signed build provenance attestation made by the GitHub Actions run that built it:

```bash
gh attestation verify kourier-smtp-2.1.0.jar --repo davils-com/kourier --signer-repo davils-com/kotlin-workflow
```

Snapshots in `https://repo.davils.com/snapshots` are neither signed nor attested and are not meant for production.
