# ADR-0005: Changes, corrections, and history of institutional facts

Status: Accepted, 10 Dec 2026 (surfaced in the review of the Module 1 requirements)

## Context

The quality attributes require that history is never rewritten (`docs/04-quality-attributes.md`). Storing validity periods in the database does not achieve that by itself. If a page offers a plain edit form on a fact that is in effect, users overwrite it: a unit is renamed in place, and every document issued under the old name now lists the new one. The same failure, in course data, breaks graduated students' transcripts when a course name is edited directly.

The problem is not specific to the organization structure. It applies to every institutional fact that documents, decisions, or other records refer to: units and positions, document numbers, decrees, quality standards, strategic statements, indicators and their targets.

## Options

1. **Leave it to each module.** Each module decides how edits work. Cheap now; the modules drift apart, and users learn a different behaviour on every page.
2. **Edit freely, keep an audit log.** The past can be reconstructed from the log, but every query "as of a date" has to replay it, and nothing stops the rewrite in the first place.
3. **One rule for all modules: edits are classified as changes or corrections, and in-effect facts have no free edit.** Each module states only its specifics.

## Decision

Option 3. Every module that holds institutional facts follows these rules.

1. **Change versus correction.** A *change* means reality changed on a date: the current record is closed on that date and a new one opened, and earlier dates keep their answer. A *correction* means the record was wrong from the start (a typo, a wrong date): it is fixed in place, because the wrong value was never true.
2. **No free edit of a fact in effect.** The user interface starts every edit of such a fact by asking which of the two it is. There is no plain "Edit" button that overwrites.
3. **Changes are grouped, dated, grounded, and approved.** A change carries an effective date, possibly in the future, and its basis (usually a decree). Related changes that take effect together are drafted, previewed, checked for consequences, approved through the route the institution's rules prescribe, and enacted as one unit: all or nothing. Approval steps are performed by the holders of the positions the route names, as of the date of the step.
4. **Corrections are deliberate.** A correction requires a reason, shows first what refers to the value (for a name: the documents issued under it), and is recorded with the value before and after.
5. **Nothing that was in effect is deleted.** It ends: a unit is dissolved, a position abolished, a number cancelled, a decree revoked, a standard superseded. Removal is allowed only for a record entered by mistake that was never in effect and that nothing refers to.
6. **Any record can be seen as of a date**, with the names and values valid on that date. Other modules ask for names as of a document's date, so documents keep showing what they were issued under.

Each module's requirements state, by reference to this ADR: which attributes carry history, what its change items are, what counts as an erratum in its domain, what is printed on documents, and the approval route of each kind of change.

## Consequences

- Users meet one behaviour across the application: on any page, an edit starts with "change or correction?".
- Every module with institutional facts needs periods, change records, and a correction log. The mechanism is built concretely in Module 1 and extracted into shared code when a second module needs it, so that its shape comes from two real cases rather than one guess.
- Approval depends on knowing who the user is and which position they hold on a date, so approval is built after the Access module, on top of the Organization module's positions and holders.
- Some edits take more steps than a plain form. Accepted: the extra step is the moment the user states what actually happened.
- The academic system (SILINCAH) is outside this application, but its course data has the same problem; this ADR is the reference for recommending the same rule there.
