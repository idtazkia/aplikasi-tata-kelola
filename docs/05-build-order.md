# Build order

The order comes from three inputs: the module dependency graph (`docs/03-modules.md`), external deadlines, and the institution's capacity to absorb change (officials and staff hold several roles each).

## Inputs

**Dependencies.** A module is built after everything it depends on. Organization has no dependencies; Accreditation depends on almost everything.

**Deadlines.**

| Date | Event | Module that needs to be ready |
|---|---|---|
| 1 Jan 2027 | New document numbering format takes effect | None before go-live. Documents set until then are numbered in sequence by hand and imported at go-live (Register reviews R1, R5) |
| Jan–Mar 2027 | Even-semester monitoring | Organization, Activities and evidence |
| Jun–Jul 2027 | First internal audit | Quality cycle |
| 2027–2028 | Re-accreditation of both study programs | Accreditation |

**Capacity.** Each release to users needs training, a short parallel run, cut-over, and several weeks of stabilization before the next one.

## Order

| # | Module | Why here |
|---|---|---|
| 0 | Walking skeleton | Proves the stack end to end (database, migrations, integration tests, pages, browser tests) on one trivial table, before any domain decision |
| 1 | Organization | Everything else refers to units, positions, and persons. Approval of change sets is completed after Access |
| 2 | Access | Login, roles, audit trail. Needs persons from Organization; see below |
| 3 | Register | Deadline 1 Jan 2027; needs issuers from Organization |
| 4 | Decrees | Needs Register, Organization, and Tawqi (as a client of its published API); position holders then follow from decrees |
| 5 | Activities and evidence | Needs Organization and Register |
| 6 | Study programs | Needs Organization, Decrees, and Activities (dossier documents are evidence files). Added 10 Dec 2026 (`docs/01-vision-and-scope.md`, changes to scope); comes before Accreditation, which reads a program's permit and status |
| 7 | Obligations | Needs Activities |
| 8 | Strategy and indicators | Needs Organization and Decrees |
| 9 | Quality cycle | Needs Strategy, Activities, Obligations |
| 10 | Accreditation | Needs nearly everything. Assessors read its exports on the accreditation site, not this application (Access review R1) |
| 11 | Integration | The API for other applications; see the next section |
| 12 | Home | The institution calendar and each person's to-do list, read from the modules above through shared interfaces. Added 12 Dec 2026 |
| 13 | User interface | Menu by role as editable data, a summary for every employee, names and layout of the pages. Analysed after the modules, against the usual order, for the reasons in [`docs/ux/01-why-now.md`](ux/01-why-now.md); finished before the first release. Added 12 Dec 2026 |
| 14 | Reference data and interview material | Facts supporting units declare before an audit or an accreditation, and what each group reads before an interview. Needs Activities (the signed source), Accreditation, and the Integration API, since lecturers and students read it in SILINCAH. Added 12 Dec 2026 |

**Why Access comes early.** Approval of changes (ADR-0005) needs to know who the user is and which position they hold, so every module with approval steps depends on Access. Organization is the exception that comes first, because Access needs its persons and positions: Module 1 delivers change sets up to the approval step, and its approval steps are completed once Access exists. Building Access right after Organization also means that:

- each later module decides its authorization rules (who may allocate a number, who may sign, who sees personal data) while its requirements are written, instead of all modules being retrofitted at once;
- every table records who created and changed its rows from the start, instead of audit columns being added to existing tables later;
- browser tests log in through one helper, called before each test; adding it early costs one helper, adding it late changes every test at once.

## Integration phase

Two directions of integration are planned differently:

- **This application as a client** of another application's published API (Tawqi for signing, later SISTER for lecturer data) is built in the module that needs it. The contract is the other application's; Decrees calls Tawqi's API in Module 4.
- **This application as a provider**: the API it offers to other applications (SILINCAH sending documents to issue and reading units and position holders, HRIS, Tawqi, others) is built in one dedicated phase. The phase defines one API structure for all consumers: resource naming, identifiers, authentication between applications, versioning, errors. Built module by module, each endpoint would set its own conventions, and the consumers would face several styles from one system.

Until the phase, modules serve their own pages only: the Register allocates numbers through this application's pages; requests from SILINCAH wait for the phase. The phase comes before the release of the governance core, since that release promises to issue SILINCAH's documents.

**Issuing a document for another application** (Register review R6). The other application sends the document's content: type, issuer, classification, subject, body, attachments, its own reference. This application applies the letterhead, allocates the number, renders the PDF, and submits it to Tawqi. Signing takes as long as the official takes, so the exchange is asynchronous: the request is accepted at once with this application's identifier, and the outcome (signed PDF and number, or rejection with its reason) is delivered later to the sender's callback, with a status endpoint for polling. The other application keeps no letterhead, number format, or PDF template. Decrees already follow this path for their own documents (Module 4), so the phase reuses it.

The provider part is Module 11 (`docs/modules/11-integration/`, guide `docs/api/integrasi.md`).

## Deployment is not release

*Deployment* is a technical event: the application runs on a server reachable by others. *Release* is an organizational one: a group of users starts working with a module. They are planned separately.

- **Development** proceeds module by module on a developer machine, with invented data.
- **First production deployment**: the governance core release, after the integration phase (Register review R5). Every register is held here from that day, SILINCAH issues no documents of its own, and the hand-kept numbers issued before it are imported. Access is in place, so no deployment happens without authentication, which the personal data requires.
- **Releases to users** follow the deployment in groups, one at a time.

| Release | Modules | Users affected |
|---|---|---|
| Governance core | 1–7 | Administrative staff, officials, unit heads |
| Planning and quality cycle | 8–9 | Quality assurance unit, unit heads |
| Accreditation | 10 | Quality assurance unit, heads of study programs |

The digital signing application (Tawqi) goes live before the first release, so every decree issued by this application is signed digitally from its first day.
