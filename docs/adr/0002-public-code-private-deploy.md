# ADR-0002: Public source, private installation repository

Status: Accepted, 10 Dec 2026

## Context

The application is licensed AGPL-3.0, is meant for reuse by other institutions, and is used as a teaching example. An installation, however, has things that must not be public: server addresses, secrets, and real institutional data (its unit tree, officials, the decree archive it imports). Personal data is protected under UU 27/2022.

## Options

1. **One private repository** with code and installation together. Simple, but no reuse, no teaching use, and every contributor sees production settings.
2. **One public repository with secrets in CI variables.** Real seed data and imports still have nowhere to live.
3. **Public source repository plus a private repository per installation** (the pattern already used for Tawqi and `tawqi-deploy`).

## Decision

Option 3. This repository holds code, generic migrations, tests with invented data, and documentation. A private `aplikasi-tata-kelola-deploy` holds, per installation: production settings, inventory and server addresses, secrets, the institution's seed data, and data imported from its current records. Importer code lives here; the data it reads does not.

## Consequences

- Tests and seeds in this repository use invented names and `*.invalid` email addresses. A test that needs real records belongs to the installation repository.
- Security cannot rely on the code being hidden. Access control is designed on the assumption that attackers have read the source.
- GitHub secret scanning with push protection is enabled on this repository, as a safety net against a credential committed by mistake.
