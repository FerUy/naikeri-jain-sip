# Naikeri JAIN-SIP

> Naikeri JAIN-SIP is cloned from [RestComm JAIN-SIP](https://github.com/RestComm/jain-sip), with the changes listed below.

## Introduction

JAIN-SIP is the standard Java API for SIP signalling (JSR 32). This repository contains the JAIN-SIP 1.2 API and its
reference implementation, originally developed at NIST and later maintained by the Mobicents, TeleStax and RestComm community.

## Changes from RestComm JAIN-SIP

* Builds and runs on Java 11.
* Maven build repaired, with a single version shared by all modules.
* TLS over NIO no longer restarts the handshake when messages are sent while the connection is still being opened.
* NIO TCP connections are kept in the connection cache while they are pending or connected, so the next message reuses
  them. Ported from [RestComm/jain-sip PR #208](https://github.com/RestComm/jain-sip/pull/208) by xqs2018.

## Build

Requirements: `JDK 11` and `Maven 3.9.x`. The parent `pom.xml` is in the `m2` folder:

```bash
git clone https://github.com/FerUy/naikeri-jain-sip.git
cd naikeri-jain-sip
mvn -f m2/pom.xml -DskipTests clean install
```

| Module | Content |
|---|---|
| `jain-sip-api` | JAIN-SIP 1.2 API (`javax.sip`) |
| `jain-sip-ri` | Reference implementation (`gov.nist.javax.sip`), including SDP and SCTP |
| `jain-sip-testsuite` | Unit tests and TCK |

## Licences

The `gov.nist`, `test` and `tools` packages fall under the NIST conditions of use, and `javax.sip` under the JAIN-SIP
specification licence. See the [licenses](licenses) folder.
