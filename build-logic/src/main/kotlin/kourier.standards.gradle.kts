/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import java.time.Duration

plugins {
    id("kourier.base")
}

kreate {
    assurance {
        standards {
            enabled = true
            reviewEvery = Duration.ofDays(365)

            inventory {
                includes.set(setOf("*.md", "kourier-*/src/**"))
            }

            rfc(5321) {
                note = "The SMTP client speaks EHLO, MAIL, RCPT, DATA with dot stuffing, RSET, NOOP and QUIT and reads " +
                    "multiline replies within a bounded number of lines."
            }
            rfc(3207) {
                note = "STARTTLS is required when offered security is StartTls; bytes sent before the handshake fail it."
            }
            rfc(4954) {
                note = "SMTP AUTH with PLAIN, LOGIN and XOAUTH2, never over a connection without TLS."
            }
            rfc(4616) {
                note = "SASL PLAIN for SMTP and IMAP."
            }
            rfc(7628) {
                note = "XOAUTH2 follows the SASL OAuth mechanisms with a bearer token taken fresh for each session."
            }
            rfc(6531) {
                note = "SMTPUTF8 is used for international local parts and refused when the server does not offer it."
            }
            rfc(6152) {
                note = "BODY=8BITMIME is declared for international mails when the server offers 8BITMIME."
            }
            rfc(1870) {
                note = "The size of a mail is declared with SIZE when the server offers it; a larger mail is refused."
            }
            rfc(2920) {
                note = "PIPELINING sends the envelope commands together when the server offers it."
            }
            rfc(3463) {
                note = "Enhanced status codes are read from replies and kept in SmtpReply.enhancedStatus."
            }
            rfc(822) {
                note = "Fetched messages are requested with the RFC822.SIZE attribute of IMAP; mails follow RFC 5322."
            }
            rfc(5322) {
                note = "Mails are rendered and parsed with folded headers, address lists and dates of this format."
            }
            rfc(2045) {
                note = "MIME headers, content types and the base64 and quoted-printable transfer encodings."
            }
            rfc(2046) {
                note = "Multipart mixed, alternative and related bodies with boundaries of secure randomness."
            }
            rfc(2047) {
                note = "Encoded words in headers are written for non-ASCII text and decoded when read."
            }
            rfc(2231) {
                note = "Parameter values with charsets, such as file names, are encoded and decoded."
            }
            rfc(6838) {
                note = "Content types are a type and a subtype of the restricted name characters of media types."
            }
            rfc(2183) {
                note = "The content disposition tells attachments from inline parts."
            }
            rfc(9051) {
                note = "Commands, responses and literals follow the subset IMAP4rev2 shares with IMAP4rev1; every message " +
                    "operation uses UIDs."
            }
            rfc(3501) {
                note = "The client works with IMAP4rev1 servers and needs no extension of them."
            }
            rfc(2177) {
                note = "IDLE watches a mailbox and is renewed before 29 minutes pass."
            }
            rfc(7888) {
                note = "LITERAL+ sends non-synchronizing literals when the server offers it."
            }
            rfc(4959) {
                note = "SASL-IR sends the initial response with AUTHENTICATE when the server offers it."
            }
            rfc(6851) {
                note = "MOVE is used when offered; otherwise messages are copied, flagged and expunged."
            }
            rfc(4315) {
                note = "UIDPLUS reports the UIDs of appended and copied messages and allows UID EXPUNGE."
            }
            rfc(6154) {
                note = "Special-use attributes of mailboxes, such as Sent and Trash, are reported."
            }
            rfc(5530) {
                note = "Response codes tell transient from permanent failures."
            }
            rfc(8314) {
                note = "Implicit TLS on ports 465 and 993 is supported and is the default for IMAP."
            }
        }
    }
}
