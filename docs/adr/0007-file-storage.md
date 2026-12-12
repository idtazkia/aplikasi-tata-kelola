# ADR-0007: Files on the application's own storage, with an encrypted copy in Google Drive

Status: Accepted, 12 Dec 2026.

## Context

The application keeps signed PDFs, evidence of activities (PDF, images, office documents), scans of old decrees, and accreditation packages. The institution has Google Workspace for Education and asked whether the files should live in Google Drive.

Two facts about Drive, checked on 12 Dec 2026:

- Storage is no longer unlimited. An institution has a pool of 100 TB shared by all its users ([Google](https://support.google.com/a/answer/10403871?hl=en)). The expected volume here is far below that.
- A service account has no storage of its own; files it creates must be in a shared drive, and one account uploads at most 750 GB a day ([Google](https://developers.google.com/workspace/drive/api/guides/limits)).

## Options

| Option | For | Against |
|---|---|---|
| 1. Originals in Drive | No disk to manage | Each page that shows a file depends on Google; a person with access to the drive can change, move or delete a signed document outside the application and its audit trail; access rules exist twice; a write to Drive cannot be part of a database transaction |
| 2. Originals on the server only | One place, one access rule | The loss of the server loses the files |
| 3. Originals on the server, an encrypted copy in a shared drive | As 2, and a copy outside the server | A backup job to run and to test |

## Decision

Option 3.

- `PenyimpananBerkas` stores each file under its SHA-256 in `tatakelola.berkas.direktori`. The name is the content's hash, so a file is never overwritten and a changed one is detectable.
- Every night the database and the new files are copied to a shared drive owned by the institution, encrypted before they leave the server. The key is kept outside both the server and Drive. The job belongs to the installation repository (ADR-0002).
- Staff may write drafts in Google Docs or Sheets. What counts as evidence is the file uploaded here.
- Nothing is purged. Purging or archiving is decided when the need arises.

## Consequences

- A backup that was never restored is not a backup: the installation repository includes a restore test, run before go-live and once a year.
- Files are written before the transaction that refers to them commits. A failed transaction leaves a file nobody refers to, which costs space and nothing else.
- Moving to an object store later changes one class, `PenyimpananBerkas`.
- Keeping personal data without a limit must be revisited: the personal data law asks for its deletion when it is no longer needed.
