# Third-Party Material

No published artifact of Kourier contains third-party code.

The SMTP, IMAP and MIME behaviour follows the RFCs named in `standards.lock`. They are specifications, not copied
material.

The build and the tests depend on libraries under their own licenses; `gradle/verification-metadata.xml` records
each of them, and the Trivy license scan of `./gradlew check` checks them. The integration tests start the container
images of Mailpit and Dovecot, pinned by digest; they are never part of a published artifact.
