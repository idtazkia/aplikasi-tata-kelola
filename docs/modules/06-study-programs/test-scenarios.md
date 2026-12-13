# Module 6: Study programs — test scenarios

Written after the design and before the code. Each scenario states what a user does and what the application must answer; it names no tables or classes. IDs are prefixed `TP` (test, program). The service tests are `SkenarioProdiTest`, one test per scenario named after its ID; the API by `ApiProdiTest`; the pages by `ProdiUiTest` for what a page adds: registering a program, the stage timeline, accreditation history, and the list on a date.

## Starting point

Module 1's fabricated history with its bodies and functions (Module 1 TS-52 onward: quality assurance carried by the Lembaga Penjaminan Mutu), Module 3's sample code lists, Module 5's activity types with the dossier type `usulan_prodi` and the SIAGA artefact kinds, and a sample of programs entered as the archive would be, in `src/test/resources/prodi/prodi-contoh.yaml`. All numbers, accreditors, and decrees are invented; the accreditor is "LAM Informatika Contoh" and the institution's accreditor "Badan Akreditasi Contoh".

| Program | Starting state |
|---|---|
| TI, SI | Operating since the permit of 2003 and 2023 (their units in the history); a minimum accreditation of 2024 replaced by a 2026 decision *Baik*, valid until 31 Dec 2027; responsible accreditor LAM Informatika Contoh |
| The institution | Accreditation decisions of 2024 and 2026, the last valid until 14 Apr 2027 |
| Kecerdasan Buatan (KB) | Proposed, submitted through SIAGA on 20 Nov 2026 with id `90001`, dossier with five documents |

The clock stands at 11 January 2027 09:00, Jakarta. Wati Contoh is the administrator of organization data.

## The program and its stage (PRG-01 to PRG-04, PRG-10, PRG-20 to PRG-22; A1, A2, A4)

| ID | Scenario | Expected |
|---|---|---|
| TP-01 | Wati registers a proposal "Desain Komunikasi Visual", S1, degree *S.Ds.*, cluster *Seni*, planned parent "Fakultas Desain" (does not exist yet), team Agus and Nina | Stage `usulan` with no document; a dossier activity held by the institution, with the SIAGA artefact list, Agus and Nina as participants |
| TP-02 | Dewi (no administrator role) registers a proposal | Refused |
| TP-03 | The decision to submit is recorded with a reference to the Senate's consideration; the submission through SIAGA id `90002` on 11 Jan 2027; then a second program with the same SIAGA id | Stage `diajukan` from 11 Jan, resting on the submission; refused: the portal id is already used |
| TP-04 | KB receives a revision request on 1 Dec 2026 due 15 Dec, answered on 10 Dec with a new curriculum document that supersedes the old one; a second request on 5 Jan 2027 due 10 Jan stays unanswered | The first shows answered; the dossier counts the new curriculum and shows the old one as superseded; the report lists the second as past its deadline |
| TP-05 | A refusal letter for DKV is recorded in the agenda; DKV is moved to `ditolak` without a letter, then with it; then a new submission | Refused without the letter; `ditolak` resting on the letter; `diajukan` again with the new submission |
| TP-06 | KB's permit is recorded as an external decree effective 1 Mar 2027; `beroperasi` is recorded on 1 Mar before any unit exists | Refused: the program's unit does not exist from that date |
| TP-07 | A change set founds unit "Kecerdasan Buatan" (type `prodi`) under the institution from 1 Mar 2027 with the permit as basis, and in the same work KB is linked to it and moved to `beroperasi` from 1 Mar | Saved; KB's stage is `diajukan` on 28 Feb and `beroperasi` on 1 Mar, without anything run on 1 Mar |
| TP-08 | KB is linked instead to the laboratory (type `bagian`); then to a `prodi` unit founded on 2 Mar | Refused: not a study program; refused: founded on another date than the permit's |
| TP-09 | DKV, at `usulan`, is moved straight to `beroperasi`; a stage change of KB dated before its previous one | Refused: the order skips a stage; refused: earlier than the last change |
| TP-10 | KB's timeline is opened | `usulan` (no document), `diajukan` (submission `90001`), `beroperasi` (the permit decree), each with its date |
| TP-11 | SI is renamed "Sistem dan Teknologi Informasi" from 1 Sep 2027 by a Module 1 change set with its decree, and its degree title row added | On 31 Aug 2027 the old name, from 1 Sep the new; the degree title with the decree that set it |
| TP-12 | PDDikti code `57201` is recorded for SI, then the same code for KB | Saved; refused: the code belongs to SI |

## Dossier readers (PRG-11, PRG-53; A3)

| ID | Scenario | Expected |
|---|---|---|
| TP-15 | KB's dossier evidence is opened by Agus (team), Fajar and Joko (LPM: quality assurance), Rina (official of the holding unit), and Eko (none of these) | Served for Agus, Fajar, Joko, Rina; not found for Eko |
| TP-16 | From 1 Feb 2027 quality assurance is carried by a task force (Module 1 TS-59) whose members include Eko and not Joko | On 1 Feb, served for Eko; not found for Joko |

## Accreditation (PRG-31 to PRG-34; A5)

| ID | Scenario | Expected |
|---|---|---|
| TP-20 | SI's accreditation is asked on 1 Jan 2025 and on 1 Jul 2026 | 1 Jan 2025: the minimum accreditation of 2024; 1 Jul 2026: *Baik*, valid until 31 Dec 2027. On 1 Jul 2026 the 2024 decision is not in force, although its own period has not ended, because the 2026 decision replaces it |
| TP-21 | An accreditation decision is recorded for DKV, which has no unit | Refused: only a program with a unit, or the institution, is accredited |
| TP-22 | The clock is set to 1 Jul 2027 (6 months before SI's accreditation ends on 31 Dec 2027; the 18 and 12-month marks passed before unit heads were recorded) and the daily check runs twice | Sari (head of SI) and the LPM officials are told once, with a link to SI; the passed 18 and 12-month reminders are not sent late; the replaced 2024 decision triggers nothing |
| TP-23 | The institution's decision ends 14 Apr 2027: the check runs on 11 Jan 2027, then on 15 Apr 2027 with no newer decision | 11 Jan: Rina (Ketua, head of the institution) and the LPM officials are told once; 15 Apr: Wati is told once that the accreditation has expired with no newer decision |
| TP-24 | TI has no head recorded (Module 1, ORG-07d); its reminder falls due on 1 Jul 2027 | Nobody receives it as head; an error naming TI is logged and Wati is told TI has no head; the LPM officials still receive it |
| TP-25 | SI's responsible accreditor changes to "Badan Akreditasi Contoh" from 1 Jan 2028 | 31 Dec 2027: LAM Informatika Contoh; 1 Jan 2028: Badan Akreditasi Contoh |

## Transfer and closure (PRG-35, PRG-40, PRG-41)

| ID | Scenario | Expected |
|---|---|---|
| TP-30 | A program "Manajemen Bisnis Syariah" transferred from "Institut Contoh" is registered with its previous permit, accreditation at transfer, 85 students, and the transfer decree; then one without the decree | Registered, starting at `beroperasi` with the transfer decree (and its unit founded by change set on the decree's date); refused without the decree |
| TP-31 | TI's closure decree is recorded effective 1 Aug 2027, intake stopping that day, with a teach-out plan; remaining students 40 on 1 Aug | Stage `penutupan` from 1 Aug; listed in teach-out in the report |
| TP-32 | A change set dissolving TI's unit is opened while 12 students remain; then after the count reaches 0 | Its page lists the consequence and enactment is refused; with 0 enacted, and TI moves to `ditutup` resting on the closure decree, its record, dossier, and accreditation history kept |

## Reading, reports, references (PRG-50 to PRG-52)

| ID | Scenario | Expected |
|---|---|---|
| TP-40 | The list of programs is asked on 1 Sep 2025 and on 1 Mar 2027 by Eko | 1 Sep 2025: TI and SI operating with their accreditation; 1 Mar 2027: TI, SI, KB operating (KB without accreditation), DKV proposed, each with stage, head, and accreditation end |
| TP-41 | The report for 1 Jan to 31 Dec 2027 | Accreditations ending (SI, TI, the institution), revision requests open or past deadline (KB's second), proposals without a decision, programs in teach-out (TI after TP-31) |
| TP-42 | `prodi:<id>` of KB is asked; then of a program that does not exist | Its name and current stage; an error for the unknown one |

## The agent API (PRG-60)

| ID | Scenario | Expected |
|---|---|---|
| TP-50 | With Wati's token: register SI as operating at installation with its permit, its name history, and its accreditation decisions in order | Each answers as the pages would; the timeline and accreditation history match the decrees; the audit trail shows Wati and the token's name |
| TP-51 | The same with Dewi's token | `422` with the rule code: only the administrator records programs |
| TP-52 | Every endpoint of the module is compared with the agent guide | Each endpoint appears in `docs/api/prodi.md`; the test fails otherwise |
| TP-53 | Wati adds an accreditor through the API and on the program page; the same code again; one without a date; Dewi tries | Listed and offered for decisions; refused as used; refused with `lembaga_wajib`; Dewi gets `403` |
