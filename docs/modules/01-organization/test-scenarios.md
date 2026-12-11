# Module 1: Organization — test scenarios

Written after the requirements review and before the services are implemented. Each scenario states what a user or another module does and what the application must answer, in the domain's terms; it names no tables or classes, so it can be checked by someone who does not program. Each becomes an automated test: first against the services, later through the pages. The service tests are `SkenarioOrganisasiTest`, one test per scenario named after its ID (TS-39 is checked inside TS-38); the approval scenarios are in `SkenarioPersetujuanTest`, where change sets on the approval route are submitted and every step decided. A fixed test clock (10 December 2026 09:00, Asia/Jakarta, movable per test) decides who exercises a position "today". The pages are tested by `OrganisasiUiTest` for the scenarios a page adds something to: the tree, the Plh prefix, warnings, the draft, preview, submission, and approval through the steps (the Ketua's proposal, then the administrator recording the Foundation's decree on its behalf), refusals in words naming the conflicting holder, the ordered choice of Plh stand-ins, corrections, and the import page.

## Starting point

Unless a scenario says otherwise, the application starts empty except for the unit types, and then the fabricated history is imported: `src/test/resources/organisasi/sejarah-contoh.yaml`, 16 change sets from the founding in 2003 to late 2026. Its events and their origin in the institution's records are listed in `event-catalogue.md`. In short:

| Date | Event (dataset) |
|---|---|
| 10 Jun 2003 | STMIK Bahari Contoh founded under Yayasan Bahari Contoh, with study program TI |
| 2004 (year only) | Ketua and chair of the foundation of that era, undocumented |
| Mar 2023 | Change of foundation to Yayasan Tazkia Cendekia; renamed STMIK Tazkia; previous Ketua ends |
| Apr 2023 | Ketua (Rina Contoh) appointed until 31 Mar 2025 |
| Aug 2023 | Study program SI opened; its head's position vacant |
| Feb 2024 | SOTK: deputies, sections, their heads; Sari Contoh is Wakil Ketua II and Plt head of SI |
| 15 Feb 2024 | Lembaga Penjaminan Mutu established (the SOTK calls it a bagian) |
| Feb 2025 | Head of the library continues after a one-year term, undocumented |
| Apr 2025 | Ketua reappointed until 31 Mar 2030 |
| 2026 (year only) | Study program secretaries, decree without number |
| Mar 2026 | Head of the library resigns; the head of the laboratory takes over the library too |
| 11–15 May 2026 | Ketua absent; Wakil Ketua I is Plh Ketua |
| 1 Jun 2026 | SOTK revision: deputies renamed; admissions, marketing and cooperation report to Wakil Ketua II |
| 1 Jul–14 Aug 2026 | Ketua on long leave; Plh for 45 days, beyond the 30-day maximum |
| 1 Sep 2026 | Wakil Ketua I obtains a doctorate |

"Refused" means nothing is saved and the user sees which rule was broken, naming the facts in conflict. "Warning" means the data is saved and the warning is listed.

## Import

| ID | Covers | Given | When | Then |
|---|---|---|---|---|
| TS-01 | ORG-25h, ORG-11a, ORG-11b | Empty application with unit types | The history is imported | 16 change sets are enacted on the import route, none with approval steps; each shows its basis and the precision of its date |
| TS-02 | ORG-25, ORG-02a | A variant of the history in which the change of foundation (Mar 2023) does not end Yayasan Bahari Contoh | The history is imported | The Mar 2023 change set is refused because two foundations would be the root at once; nothing of that change set is applied; the import stops there and reports it |

## The structure on a date

| ID | Covers | Given | When | Then |
|---|---|---|---|---|
| TS-03 | ORG-06 | History | The structure is shown for 1 Jan 2010 | Yayasan Bahari Contoh › STMIK Bahari Contoh › Teknik Informatika |
| TS-04 | ORG-02a, ORG-04, ORG-06 | History | The structure is shown for 1 Jun 2023 | Yayasan Tazkia Cendekia › STMIK Tazkia › Teknik Informatika; Yayasan Bahari Contoh is not shown |
| TS-05 | ORG-06 | History | The structure is shown for 1 Mar 2024 | STMIK Tazkia has two study programs, eight sections, and Lembaga Penjaminan Mutu |
| TS-06 | ORG-05, ORG-19 | History | The institution's name is asked for 28 Feb 2023 and for 1 Mar 2023 | "STMIK Bahari Contoh", then "STMIK Tazkia"; both answers belong to the same unit |
| TS-07 | ORG-06, ORG-26 | History | The history of the institution is shown | Founded 10 Jun 2003; moved to Yayasan Tazkia Cendekia and renamed in Mar 2023 (month precision); each entry links to its change set and basis |
| TS-08 | ORG-02 | History | A change set places a study program under Bagian Sumber Daya Manusia | Refused, naming both types: a study program may sit only under an institution |

## Positions and reporting lines

| ID | Covers | Given | When | Then |
|---|---|---|---|---|
| TS-11 | ORG-07, ORG-19 | History | The title of Wakil Ketua II is asked for 31 May 2026 and 1 Jun 2026 | "Wakil Ketua II (Sarana Prasarana, Administrasi Umum dan Keuangan)", then "Wakil Ketua Bidang Sumberdaya dan Kerjasama" |
| TS-12 | ORG-08, ORG-08a | History | The org chart is shown for 31 May 2026 and 1 Jun 2026 | The head of admissions, marketing and cooperation reports to Wakil Ketua I, then to Wakil Ketua II |
| TS-13 | ORG-08, ORG-02a | History | The Ketua's superior is asked for 1 Jan 2020 and 1 Jan 2024 | The chair of Yayasan Bahari Contoh, then the chair of Yayasan Tazkia Cendekia |
| TS-14 | ORG-07a | History | A change set effective 1 Jan 2027 moves Operator PDDikti from Lembaga Penjaminan Mutu to Bagian Administrasi Akademik dan Kemahasiswaan | For 31 Dec 2026 the position is under the quality unit, for 1 Jan 2027 under the academic section; its holder is the same person on both dates |
| TS-15 | ORG-07b, ORG-24 | History | A change set effective 1 Jan 2027 abolishes the position of head of SDM, whose holder's term runs to 31 Jan 2029 | Refused, listing the holding still open; the same change set with the holding ended on 31 Dec 2026 is enacted |
| TS-16 | ORG-07c, ORG-10b | History | The chair of the foundation (an external person) is appointed head of SI | Refused: a signing position is held by employees only |

## Holders

| ID | Covers | Given | When | Then |
|---|---|---|---|---|
| TS-17 | ORG-16, ORG-18 | History | Holders of the Ketua's position, and vacant positions, are asked for 15 Mar 2023 | No Ketua; the vacant positions include Ketua and head of TI |
| TS-18 | ORG-12a, ORG-16, ORG-12e | History | Holders of the head of SI are asked for 1 Mar 2024 | Sari Contoh, status Plt, printed "Plt. Koordinator Program Studi Sistem Informasi" |
| TS-19 | ORG-13, ORG-17 | History | The positions of Sari Contoh are asked for 1 Mar 2024 | Wakil Ketua II (definitive) and head of SI (Plt) |
| TS-20 | ORG-13, ORG-17 | History | The positions of Joko Contoh are asked for 1 Apr 2026 | Head of the laboratory, Operator PDDikti, head of the library |
| TS-21 | ORG-12b, ORG-12e | History | Holders of the Ketua's position are asked for 13 May 2026 | Rina Contoh (definitive, absent) and Budi Contoh printed "Plh. Ketua" |
| TS-22 | ORG-12b | History | A Plh Ketua is appointed for 1–5 Oct 2026 without an absence of the Ketua | Refused: a Plh stands in only during an absence |
| TS-23 | ORG-12c | History | Warnings are listed for 31 Jul 2026 | The Plh Ketua from 1 Jul to 14 Aug 2026 (45 days) exceeds the 30-day maximum |
| TS-24 | ORG-12 | History | A second definitive Ketua is appointed from 1 Jan 2027 | Refused, naming Rina Contoh and her term to 31 Mar 2030 |
| TS-25 | ORG-15 | History | Rina Contoh is appointed Ketua again from 1 Apr 2030 to 31 Mar 2035 | Saved, with the warning "exceeds two consecutive terms (Statuta Pasal 9)" |
| TS-26 | ORG-12b | History | An absence of the Ketua is recorded for 1–5 Feb 2027; then, separately, the same with Wakil Ketua I also absent on those dates | The application proposes Wakil Ketua I as Plh; in the second case Wakil Ketua II |
| TS-27 | Design D1, ORG-12e | History | The Wakil Ketua I is printed for 31 Aug 2026 and 1 Sep 2026 | "Budi Contoh, M.Kom.", then "Dr. Budi Contoh, M.Kom." |
| TS-28 | ORG-10, ORG-10a | Empty | An employee is saved without NIP; another without NIDN; an external person without NIP | Refused; saved; saved |
| TS-29 | ORG-12a | History | A Plt head of TI is appointed from 1 Jan 2027 while the definitive head's term runs | Refused: a Plt fills a vacancy and cannot overlap a definitive holder |

## Missing documents

| ID | Covers | Given | When | Then |
|---|---|---|---|---|
| TS-30 | ORG-20a, ORG-25h | History | Facts without a decree are listed for 1 Apr 2026, imported facts only | Includes the chair of Yayasan Tazkia Cendekia, the Ketua's second term, the study program secretaries, and the laboratory head's holding of the library, each with its basis; for 1 Jan 2010 it includes the Ketua of that era as undocumented |
| TS-31 | ORG-11b | History | The study program secretaries and the SOTK appointments are shown | Their start is shown as "2026" and "Februari 2024", not as an invented day |
| TS-32 | ORG-11a | History | The head of the library is asked for 1 Jun 2025 | Maya Contoh, whose holding since Feb 2025 is undocumented: the decree's term ended in Jan 2025 |

## Making changes

| ID | Covers | Given | When | Then |
|---|---|---|---|---|
| TS-33 | ORG-21, ORG-22, ORG-23 | History | A draft change set renames Bagian Sumber Daya Manusia to "Bagian Kepegawaian" from 1 Jan 2027, and its preview is opened | The structure for 1 Feb 2027 still shows the old name to everyone; the preview shows both structures with the name marked as changed |
| TS-34 | ORG-25 | TS-33 | The change set is enacted on 15 Dec 2026 | For 31 Dec 2026 the old name, for 1 Jan 2027 the new one |
| TS-35 | ORG-06a, ORG-24 | History | A change set dissolves the library from 1 Jan 2027 | Refused, listing the head's position and its open holding; with those ended or moved in the same change set, enacted |
| TS-36 | ORG-06b | History | A change set merges Bagian Administrasi Umum dan Keuangan and Bagian SDM into "Bagian Keuangan dan SDM" from 1 Jul 2027, moving both heads' positions to the new unit | Enacted; the new unit lists both as predecessors; each old unit lists the new one as successor |
| TS-37 | ORG-25 | History | A change set of three items whose third is refused is enacted | Nothing is applied, including the first two items |
| TS-38 | ORG-02, ORG-04, ORG-05, ORG-25 | History | Unit type "fakultas" is added with its rules; a change set effective 1 Sep 2027 establishes Fakultas Teknologi Informasi, moves SI and TI under it, and renames the institution Universitas Tazkia | No schema change is needed; the structure for 31 Aug 2027 is unchanged, for 1 Sep 2027 shows the faculty level |
| TS-39 | ORG-19 | TS-38 | The issuing institution of a document dated 15 Aug 2027 is shown | "STMIK Tazkia", even after the conversion |
| TS-40 | ORG-12f, ORG-12c | History | A change set lowers the Plh maximum to 14 days from 1 Jan 2027; a 20-day Plh Ketua is recorded in Feb 2027 | The Feb 2027 Plh is warned against 14 days; the 45-day Plh of 2026 is still judged against 30 days |

## Corrections and removal

| ID | Covers | Given | When | Then |
|---|---|---|---|---|
| TS-41 | ORG-27 (E10) | History | The NIP of Tono Contoh is corrected from T-0007 to T-0070 with a reason; then without a reason | Saved, with the old value, new value and reason recorded; refused |
| TS-42 | ORG-27 | History | A typo in the laboratory's name is corrected | All dates show the corrected name; the correction is recorded; the impact shown before saving counts the documents issued under the name (none until the Register module) |
| TS-43 | ORG-20 | History | A person entered by mistake, holding nothing, is removed; then Joko Contoh is removed | Removed; refused, directing the user to end the holdings instead |
| TS-44 | ORG-28 | History | Unit type "bagian" is deleted; then an unused type | Refused (units of that type exist); deleted |

## Approval

| ID | Covers | Given | When | Then |
|---|---|---|---|---|
| TS-45 | ORG-25a, ORG-25b | History | The SDM rename of TS-33 is submitted | Its route: Ketua proposes, the foundation decides; no Senate step |
| TS-46 | ORG-25b | History | A change set appointing a definitive head of SI is submitted | Its route includes the Senate's consideration |
| TS-47 | ORG-25c | History | A change set is submitted on 13 May 2026 | The proposal step is offered to Budi Contoh as "Plh. Ketua" |
| TS-48 | ORG-25d | A submitted change set | The approver returns it without a note; the proposer tries to approve it | Refused; refused |
| TS-49 | ORG-25e | A submitted change set | Its items are edited | Refused until it is returned to draft, after which approval restarts |
| TS-50 | ORG-25g | History | A new chair of Yayasan Tazkia Cendekia is recorded on the record-only route; then the same change set with a rename of an STMIK unit added | Enacted without approval steps; refused on the record-only route |
| TS-51 | ORG-25f | A submitted change set | Each step is decided | The next approver is notified; the proposer is notified of return, rejection, approval and enactment |

## Bodies and functions (ORG-09a to ORG-09f, added 11 Dec 2026)

Starting point: the history above, plus one change set dated 1 Jan 2027 (in the history file) that records quality assurance as the function of the Lembaga Penjaminan Mutu for the whole institution, and the Senate's members: the Ketua, both Wakil Ketua, and the heads of SI and TI ex officio; Agus Contoh and Nina Contoh as elected lecturer representatives; Ketua Senat (Gita Contoh) as `ketua` ex officio and Dedi Contoh as `sekretaris` in person.

| ID | Requirement | Given | Scenario | Expected |
|---|---|---|---|---|
| TS-52 | ORG-09a, ORG-09b | History | The Senate's members on 11 Jan 2027 are asked | Gita Contoh (ketua, as Ketua Senat), Dedi Contoh (sekretaris), Rina, Budi, Sari (twice: as Wakil Ketua II and as head of SI), Dedi (as head of TI, besides his seat as sekretaris), Agus, Nina (anggota); each seat with how it is held |
| TS-53 | ORG-09b | History | Wakil Ketua I passes from Budi to Eko on 1 Mar 2027; the members on 28 Feb and on 1 Mar are asked | Budi on 28 Feb, Eko on 1 Mar; nothing about the Senate was changed by hand |
| TS-54 | ORG-09c | History | A change set makes Rina Contoh (Ketua) sekretaris of the Senate; then one ends Dedi's sekretaris seat without another | Refused: a leader of the institution may not be sekretaris; refused: the Senate must have one sekretaris |
| TS-55 | ORG-09a, ORG-09c | History | A Dewan Penyantun is formed by decree with four members, two of them external persons (Yudi Contoh, Hadi Contoh); then with five | Refused: at least five members; formed, external persons accepted as members in person |
| TS-56 | ORG-09a | History | A task force "Tim Penyusun SPMI" is formed from 1 Feb to 30 Jun 2027 with three members | Listed on 1 Mar 2027 with its members; not listed on 1 Jul 2027; its decree shown |
| TS-57 | ORG-09d, ORG-09e | History | Who carries quality assurance for SI on 11 Jan 2027 | The officials of the Lembaga Penjaminan Mutu: Fajar (Kepala), Dewi (Sekretaris), Joko (Operator PDDikti) |
| TS-58 | ORG-09d, ORG-09e | History | From 1 Mar 2027 quality assurance for SI is assigned to the head of SI (the integrated model for one program); asked for SI and for TI on 1 Mar | SI: Sari Contoh (nearest scope); TI: the LPM officials |
| TS-59 | ORG-09d | History | The LPM assignment ends on 31 Jan 2027 and the task force of TS-56 carries quality assurance for the institution from 1 Feb | Asked for TI on 1 Mar 2027: the task force's members |
| TS-60 | ORG-09e | History | Every assignment ends on 30 Jun 2027; asked for TI on 1 Jul | An error, not an empty answer: logged, and the administrator is notified that nobody carries quality assurance for TI |
| TS-61 | ORG-09f | History | The Senate after migration; then the change set of TS-46 is submitted | The Senate is a body, no longer a unit of the tree; Ketua Senat is its ketua ex officio; the route of TS-46 still includes the Senate's step, offered to Gita Contoh |

## Coverage

Every requirement maps to at least one scenario, or to the schema tests where the rule is a database invariant with nothing for a user to see beyond the refusal.

| Requirement | Scenarios | Schema tests |
|---|---|---|
| ORG-01 | — | Module 0 tests (unit types) |
| ORG-02, ORG-02a | TS-02, TS-04, TS-08, TS-13, TS-38 | Type rule, one root |
| ORG-03, ORG-04 | TS-03, TS-04, TS-38 | Overlapping parent, cycle, link outside periods |
| ORG-05, ORG-06 | TS-03 to TS-07, TS-38 | Name coverage |
| ORG-06a, ORG-06b | TS-35, TS-36 | Dissolving a unit with children or positions |
| ORG-07 to ORG-07c | TS-11, TS-14 to TS-16 | |
| ORG-08, ORG-08a | TS-12, TS-13 | Reporting cycle |
| ORG-09 | — | Not testable: single seat is the absence of a feature (Q1) |
| ORG-09a to ORG-09c | TS-52 to TS-56, TS-61 | Membership within the body's period, one ketua and one sekretaris per body |
| ORG-09d, ORG-09e | TS-57 to TS-60 | One assignment per function and scope at a time |
| ORG-09f | TS-61 | |
| ORG-10 to ORG-10b | TS-16, TS-28 | NIP required, signing position for employees |
| ORG-11 to ORG-11b | TS-01, TS-31, TS-32 | |
| ORG-12, ORG-12a | TS-18, TS-24, TS-29 | One definitive or Plt, one Plh |
| ORG-12b, ORG-12c, ORG-12e, ORG-12f | TS-21 to TS-23, TS-26, TS-40 | Plh within an absence |
| ORG-12d | — | Deferred to the Register module (design D4) |
| ORG-13, ORG-14 | TS-19, TS-20 | Holding within the position |
| ORG-15 | TS-25 | |
| ORG-16 to ORG-19 | TS-06, TS-11, TS-17 to TS-21, TS-39 | |
| ORG-20, ORG-20a | TS-30, TS-43 | |
| ORG-21 to ORG-25 | TS-02, TS-33 to TS-38 | |
| ORG-25a to ORG-25g | TS-45 to TS-51 | ORG-25a revised: the final approval enacts (design, section 4) |
| ORG-25h | TS-01, TS-30 | |
| ORG-26 | TS-07 | |
| ORG-27, ORG-28 | TS-41, TS-42, TS-44 | |
