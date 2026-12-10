# Module 1: Organization — events in the institution's records

The test data for this module is fabricated (`src/test/resources/organisasi/sejarah-contoh.yaml`), but the kinds of events in it, and their order, come from the institution's real records. This catalogue lists those kinds. It was compiled from the statute, the SOTK, the archive of decrees issued 2024–2026 (62 entries), the documents on the institution's legal status, and the current list of officials, read on the maintainer's machine. It contains no personal data: no names, no staff numbers, and the personnel events in the dataset are moved to other positions and dates than the real ones.

## Findings about the records themselves

| Finding | Count | Consequence for the dataset |
|---|---|---|
| Decrees whose day of issue is unknown; the month is known from the number (Roman numeral) | 49 of 62 | Most change sets have date precision "month" (ORG-11b) |
| Decrees without a number, or with a number that could not be read | 15 of 62 | Basis "other evidence" or "undocumented" (ORG-11a) |
| Two documents carrying the same number | 2 cases | Not an Organization concern; belongs to the Register module. Noted, not in the dataset |
| Appointments recorded in decrees that no longer match the people actually in office | several | The dataset has undocumented continuations and changes (R6) |
| Plh (daily acting) arrangements | none recorded | Fabricated from the statute (Pasal 10), since the rule exists even if no decree shows it |

## Event kinds

| # | Event observed | Where seen | Requirements exercised |
|---|---|---|---|
| E1 | The institution founded under a predecessor name and a predecessor foundation | Legal status documents | ORG-02a, ORG-03, ORG-25h |
| E2 | Change of foundation (*alih kelola*) and rename of the institution, on one date: one root unit ends, another begins, the institution moves under it and takes a new name | Legal status documents | ORG-02, ORG-04, ORG-05, one root at a time |
| E3 | The Ketua appointed by the foundation's decree, then reappointed for a second term | Decree archive | ORG-11, ORG-15 (consecutive terms) |
| E4 | The SOTK establishes the structure in one batch: units, positions, reporting lines, and a decree per head, all in one month | SOTK, decree archive | ORG-21, ORG-25 (many items, one effective date), precision "month" |
| E5 | The statute and the SOTK name the deputies' portfolios differently, with cooperation under different deputies, issued in the same month | Statute, SOTK | ORG-07, ORG-08. The dataset turns the conflict into a sequence (a later SOTK revision), so that rename and reporting-line change are exercised; the simultaneous conflict is a scenario of its own |
| E6 | A unit established by its own decree under a different name and type than the SOTK lists (a *lembaga* in one, a *bagian* in the other) | Decree archive, SOTK | ORG-11a (basis notes the conflict) |
| E7 | A study program headed by a *Pejabat Sementara* (the statute's Pejabat, a Plt) who is also a deputy | Decree archive | ORG-12a, ORG-13 |
| E8 | An appointment decree states a one-year term; the holder stays in office without a new decree | Decree archive, list of officials | ORG-11a (undocumented continuation), ORG-20a |
| E9 | A section head resigns; the head of another section takes over both sections | List of officials | Early end of a holding, ORG-13 |
| E10 | One person carries two different staff numbers in two decrees | Decree archive | ORG-27 (correction) |
| E11 | Positions created later without a numbered decree (study program secretaries) | Decree archive | ORG-11a, ORG-20a |
| E12 | Committees, task forces, the Senate's composition | Decree archive | Out of scope (Q1); not in the dataset |
| E13 | Functional assignments (data operator, person in charge of internal and external quality assurance) appointed by decree | Decree archive | Recorded as single-seat positions in the quality unit; the scenarios test whether that is adequate |
| E14 | The Ketua absent; a deputy acts as Plh | Statute Pasal 10 (no decree seen) | ORG-12b, ORG-12c |
| E15 | Planned conversion to a university: faculty level added, study programs moved under faculties, institution renamed | Institution's conversion project | ORG-02 (new type without migration), ORG-04, ORG-25 (future effective date) |
