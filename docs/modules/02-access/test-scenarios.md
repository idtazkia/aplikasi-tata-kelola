# Module 2: Access — test scenarios

Written after the design and before the code. Each scenario states what a user does and what the application must answer; it names no tables or classes. IDs are prefixed `TA` (test, Access) so they do not collide with Module 1's `TS`. The browser tests are `AksesUiTest`, one test per scenario named after its ID. `SkenarioAksesTest` holds what no page shows: the 12-hour limit (TA-07, which no browser test can wait for), the configuration's grant (TA-10, which needs another first administrator), an email changed in Google and then corrected (TA-05), the installation account linked to an employee (design A1), the audit columns (TA-20), and the database's refusals (TA-21, TA-23, TA-24).

## Starting point

Unless a scenario says otherwise, Module 1's fabricated history is imported (`src/test/resources/organisasi/sejarah-contoh.yaml`), and the installation is configured with:

| Setting | Value |
|---|---|
| Allowed domain | `contoh.invalid` |
| First administrator | `admin@contoh.invalid` (not a person in the history) |

Persons used below, all invented:

| Person | Kind | Positions in the history |
|---|---|---|
| Rina Contoh | Employee | Ketua since Apr 2023; absent 11–15 May 2026 |
| Budi Contoh | Employee | Wakil Ketua I; Plh Ketua 11–15 May and 1 Jul–14 Aug 2026 |
| Sari Contoh | Employee | Wakil Ketua II; Plt head of SI |
| Eko Contoh | Employee | Ketua of the founding era; none since 2023 |
| Hadi Contoh | External | Chair of the Foundation |

Signing in goes through a stand-in for Google that lets the test choose the email, the hosted domain, and whether the email is verified.

## Signing in

| ID | Scenario | Expected |
|---|---|---|
| TA-01 | Eko opens the structure page without signing in | Sent to the sign-in page; after signing in with his verified office email, back on the structure page with his name in the header. The trail records the sign-in |
| TA-02 | Someone signs in with an email Google reports as not verified | Refused: the email is not verified. Recorded with the reason |
| TA-03 | Someone signs in with a verified account from another domain, and with a personal account (no hosted domain) | Refused both times: the domain is not allowed |
| TA-04 | Hadi (external) signs in; then an email no one holds | Both refused with the same message: only employees of the institution may sign in. Nothing tells which email is recorded |
| TA-05 | Eko signs in again later; Google's subject is the one linked at his first sign-in | Admitted. The same email from a different Google subject is refused: the account does not match, contact the administrator |
| TA-06 | Eko signs out | Back on the sign-in page with a note that he signed out; the structure page asks for sign-in again. The trail records the sign-out |
| TA-07 | The 12-hour limit: a session signed in 12 hours and one minute ago makes a request | The session ends; the sign-in page says the session expired |

## A new installation

| ID | Scenario | Expected |
|---|---|---|
| TA-08 | Nothing has been imported. The first administrator signs in | Admitted as the installation administrator, with both roles; the import page opens. Eko's email is refused: he is not recorded yet |
| TA-09 | After the import, the installation administrator grants Sari the system administrator role | The installation administrator's session ends at the next page, saying the institution now has its own system administrator; signing in again with the first administrator's email gives the same answer |
| TA-10 | The first administrator's email is Sari's; no one holds the system administrator role | Sari signs in and holds the system administrator role, recorded as granted by the installation's configuration |

## What a user may do

| ID | Scenario | Expected |
|---|---|---|
| TA-11 | Eko, with no role, reads the structure and his own page | Allowed. Change sets, import, unit types, corrections, and access pages are refused with "not permitted", and their links are not shown |
| TA-12 | The system administrator grants Eko the role of administrator of organization data, with a reason | Eko can open change sets on his next click, without signing in again. The grant lists who granted it, when, and why |
| TA-13 | The role is revoked with a reason | Eko's next click on a change set is refused. The history keeps the grant and the revocation |
| TA-14 | A grant without a reason; a grant to Hadi (external); a second grant of a role Eko holds | Refused, each with its reason |
| TA-15 | Budi and Rina open their own page for 12 May 2026 | Budi: his deputy position and Plh. Ketua. Rina: no position with authority that day (absent). For 16 May, Rina has Ketua again and Budi only his deputy position |
| TA-16 | Sari opens her own page today | Her deputy position, by today's name, and the head of SI prefixed Plt. |
| TA-17 | The system administrator blocks Eko's sign-in with a reason while Eko is signed in | Eko's next click ends his session with "your access is blocked". Signing in again is refused. After the block is lifted, he signs in |

## Personal data

| ID | Scenario | Expected |
|---|---|---|
| TA-18 | Eko opens Rina's page, then his own | Rina's page shows her name, titles, and office email, but not her phone, NIP, or NIDN. His own shows all of his |
| TA-19 | The administrator of organization data opens Rina's page, then their own | Rina's page shows everything; the trail records that her personal data was viewed, and by whom. Their own page records nothing |

## Audit trail

| ID | Scenario | Expected |
|---|---|---|
| TA-20 | The administrator drafts a change set and edits it | The change set records who created it and who changed it last, and when |
| TA-21 | A write with no acting account (no request, no named actor) | Refused by the database: the actor is unknown |
| TA-22 | The administrator enacts a change set, corrects a name, removes a person entered by mistake; the system administrator grants a role | The trail page lists each with time, person, capacity, and what was acted on, newest first |
| TA-23 | The code is searched for a statement that changes or deletes a trail entry | None exists. The database itself does not prevent it (ADR-0003) |
| TA-24 | The administrator tries to remove Eko as entered by mistake, after Eko has signed in | Refused: the person has signed in to the application, so the record is not a mistake |

## Security of the pages

| ID | Scenario | Expected |
|---|---|---|
| TA-25 | A form is submitted without the anti-forgery token | Refused; nothing is saved |
| TA-26 | Any page | Carries the Content Security Policy of ADR-0006; the page raises no script error under it (checked by every browser test) |

## Coverage

| Requirement | Scenarios |
|---|---|
| ACC-01, ACC-02 | TA-01 to TA-04 |
| ACC-03 | TA-02 to TA-05 |
| ACC-04 | TA-05 |
| ACC-05 | TA-17, TA-09 |
| ACC-06 | TA-06, TA-07 |
| ACC-10 | TA-12, TA-13 |
| ACC-11 | TA-15, TA-16 |
| ACC-12 | TA-12 to TA-14 |
| ACC-13 | TA-11 |
| ACC-14 | TA-18, TA-19 |
| ACC-15 | TA-08 to TA-10 |
| ACC-16 | Deferred to the approval steps (design, section 2) |
| ACC-20 | TA-20, TA-21 |
| ACC-21, ACC-22 | TA-01, TA-02, TA-06, TA-22 |
| ACC-23 | TA-23 |
| ACC-24 | TA-19 |
| ACC-30 | TA-01, TA-11 |
| ACC-31 | TA-25 |
| ACC-32 | TA-26 |
| ACC-33 | Every browser test signs in through the stand-in provider |
| Design A3 | Checked by hand: the migration refuses a database holding Module 1 rows |
