# Module 2: Access — requirements

Status: **reviewed by the product owner, 10 Dec 2026.** The review is in `review.md`: one requirement arrived while the draft was being written (assessors do not sign in, R1), and every proposed answer to the questions at the end was accepted (R2).

## Sources

| Source | Used for |
|---|---|
| `docs/01-vision-and-scope.md`, `docs/04-quality-attributes.md` | Login through the institution's Google Workspace, shared with another institution of the same foundation; the token carries the domain but not the organizational unit; personal data under UU 27/2022 |
| `docs/02-context.md` | Google Workspace as the only login (OpenID Connect), needed before the first deployment |
| `docs/05-build-order.md` | Why Access comes second: approval needs identity; audit columns from the start; one login helper for browser tests |
| Module 1 requirements ORG-10, ORG-10a, ORG-25a to ORG-25g, review R11 | Persons and their office email; approval steps performed by position holders; the Foundation has no accounts |
| Tawqi, the institution's signing application (same stack) | A working Google login: verified email, domain allow-list, registered accounts only, a stand-in identity provider in tests |

## Problem

Every page of the application is open, and nothing records who changed what. Module 1's approval steps (ORG-25a to ORG-25f) cannot be built: a step is performed by the holder of a position on the date of the step, so the application must know which person is using it.

The institution's Google Workspace is shared with another institution of the same foundation. A Google account in the domain proves the user belongs to the foundation's workspace, not that they work at STMIK Tazkia, and Google's token does not say which.

## Actors

| Actor | Does |
|---|---|
| Employee of the institution (ORG-10) | Signs in with their office Google account; sees what their positions and roles allow |
| Position holder, including Plt and Plh | Performs the approval steps of their position (Module 1) and, later, of other modules |
| Administrator of organization data | Maintains organization data (Module 1); a role, not a position |
| System administrator | Grants and revokes roles; blocks and unblocks sign-in; reads the audit trail |
| Person outside the institution (the Foundation's personnel, assessors, auditors) | No account. The Foundation's decisions are recorded by the administrator (ORG-25g, Module 1 R11); assessors and auditors read the Accreditation module's exports on the accreditation site (R1) |

## Glossary

| Term | Meaning |
|---|---|
| Account | The link between a person recorded in Organization and a Google identity; created on the person's first sign-in |
| Role | A permission set granted to a person independently of positions, e.g. administrator of organization data |
| Authority of a position | What the holder of a position may do because they hold it on that date, e.g. propose a change set as Ketua |
| Audit trail | The append-only record of sign-ins and of every change: who, in which capacity, when, what |

## Requirements

### Signing in

- **ACC-01** Users sign in only through the institution's Google Workspace (OpenID Connect). The application stores no passwords.
- **ACC-02** A sign-in is admitted only when all hold: Google reports the email as verified; the hosted-domain claim and the email's domain are both in the installation's allow-list; and the email belongs to an **employee** recorded in Organization (ORG-10). The last condition is what separates this institution's staff from the other institution in the shared workspace.
- **ACC-03** A refused sign-in shows the reason in terms the user can act on (not an employee of this institution, email not verified, domain not allowed) and is recorded in the audit trail with the reason. It never reveals whether another person's email is recorded.
- **ACC-04** On the first admitted sign-in the account is linked to Google's stable subject identifier. Later sign-ins are matched by subject, so a changed email in Google does not lose the account; a mismatch between subject and recorded email is refused and recorded until an administrator resolves it.
- **ACC-05** A person who is no longer an employee, whose record is removed, or whose sign-in is blocked cannot sign in, and their open sessions end at their next request. Until an HR application supplies the end of employment, the system administrator blocks a person who has left, with a reason; the block can be lifted and keeps its history (R3).
- **ACC-06** Sessions end after 30 minutes of inactivity and 12 hours after sign-in, whichever comes first (Q4). Signing out ends the session in the application; it does not sign the user out of Google.

### What a user may do

- **ACC-10** What a user may do is decided on every request, from the user's roles and the positions they hold **on that day** (Module 1, ORG-16). Rights follow a change of positions without signing in again.
- **ACC-11** A Plt has the authority of the position they fill. A Plh has the authority of the position during the absence they cover (ORG-12b), limited by the acting policy where it restricts them (ORG-12d, enforced by the modules that issue documents). The absent holder does not exercise the position's authority during the absence (Q1).
- **ACC-12** Two roles exist at first: administrator of organization data and system administrator (Q2); later modules add their own. Roles are granted and revoked by a system administrator, with a reason, and keep their history (who held the role, from when to when, granted by whom). A role is not removed from the record when revoked (ADR-0005).
- **ACC-13** Every employee who can sign in may read the organization structure, positions, and holders, now and on past dates (Module 1 actors: "any staff member").
- **ACC-14** Personal data beyond name, titles, and office email (mobile phone, NIP, NIDN) is shown only to the person themselves and the administrator of organization data; HR joins when the institution has an HR application (Q3).
- **ACC-15** The first system administrator is named in the installation's configuration, since no one could grant the role otherwise. Every later grant goes through the application.
- **ACC-16** A user who holds several positions acts in one capacity at a time where the capacity is recorded (an approval step records "as Ketua" or "as Plh Ketua"); the application asks which when more than one applies.

### Audit trail

- **ACC-20** Every table that records facts carries who created and who last changed each row, and when; the person is the account's person, never a free-text name.
- **ACC-21** Every change set step, enactment, correction (ORG-27), removal, and role grant records the person and the capacity they acted in.
- **ACC-22** Sign-ins, refused sign-ins, and sign-outs are recorded with time and reason.
- **ACC-23** The audit trail is append-only: no page or service edits or deletes it.
- **ACC-24** Viewing the fields of ACC-14 for another person is recorded (Q5).

### Security of the pages

- **ACC-30** Every page except the sign-in page and the static assets requires a signed-in user.
- **ACC-31** Every form, including requests made by HTMX, is protected against cross-site request forgery.
- **ACC-32** The Content Security Policy of ADR-0006 moves into the security configuration; the session cookie is HttpOnly, Secure outside development, and SameSite.
- **ACC-33** There is no way to sign in that bypasses Google in a production build. Tests and local development sign in through a stand-in OpenID Connect provider (a container, as in Tawqi), so the same code path runs in tests and in production.

## Out of scope for this module

| Item | Where |
|---|---|
| Approval routes and steps of change sets | Completed in Module 1 right after this module (ORG-25a to ORG-25f, scenarios TS-45 to TS-51) |
| Assessors' and auditors' access | Accreditation module exports, published on the accreditation site, openly or behind Cloudflare Access (email one-time PIN). No accounts in this application (R1) |
| The Foundation's personnel | No accounts (Module 1, R11) |
| Second factor (TOTP) | Q6 |
| Who may sign which document type | Register and Decrees (ORG-12d); Tawqi for the signing itself |
| Accounts for other applications calling this one | Integration phase |

## Questions for the product owner

| # | Question | Why it matters | Proposed answer |
|---|---|---|---|
| Q1 | ~~While a Plh stands in, does the absent holder keep the position's authority (e.g. approve a change set from abroad)?~~ | | Decided in review (R2): no; during a recorded absence the authority passes to the Plh, and the holder's other positions are unaffected (ACC-11) |
| Q2 | ~~Which roles are needed now?~~ | | Decided in review (R2): two roles, administrator of organization data and system administrator; later modules add their own (ACC-12) |
| Q3 | ~~Who sees mobile phone, NIP, and NIDN of other people?~~ | | Decided in review (R2): the person themselves, the administrator of organization data, and later HR; everyone else sees name, titles, office email (ACC-14) |
| Q4 | ~~Inactivity timeout and maximum session length?~~ | | Decided in review (R2): 30 minutes inactive, 12 hours maximum (ACC-06) |
| Q5 | ~~Should viewing another person's personal data be recorded?~~ | | Decided in review (R2): yes, for the fields of Q3 only (ACC-24) |
| Q6 | ~~Second factor at sign-in?~~ | | Decided in review (R2): not now; Google Workspace's 2-step verification, enforced by the workspace administrator; revisited before the first deployment |
| Q7 | ~~Is the domain allow-list one domain or several?~~ | | Decided in review (R2): configured per installation, one or more domains, no default value (ACC-02) |
