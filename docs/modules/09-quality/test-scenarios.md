# Module 9: Quality cycle — test scenarios

Written after the design and before the code. Each scenario states what a user does and what the application must answer; it names no tables or classes. IDs are prefixed `TQ` (test, quality). The service tests are `SkenarioMutuTest`, one test per scenario named after its ID; the API by `ApiMutuTest`; the pages by `MutuUiTest` for what a page adds: an auditee's checklist with self-assessment, a finding with its RTL and verification, an RTM with frozen inputs, the cycle report.

## Starting point

Module 1's fabricated history, Module 5's activity types, and Module 8's invented chain (`rantai-contoh.yaml`) with its VMTS and Renstra in force. Added for this module:

- by change set dated 1 Jan 2027: the heads of TI (KPS TI, Dedi Contoh) and the institution recorded; LPM already carries `penjaminan_mutu` (Fajar Contoh heads it, Dewi Contoh is its secretary);
- activity types `ami`, `rtm`, `monev`, `survei_kepuasan`, `benchmarking` in `src/test/resources/mutu/jenis-kegiatan-mutu.yaml`, named in the test configuration; `ami` requires `surat_tugas` and `laporan`, `rtm` requires `notulen`, the others `laporan`;
- an invented standards book `STANDAR-CONTOH` in `src/test/resources/mutu/standar-contoh.yaml`. None of its text is the institution's:

| Code | Statement | Indicator | Link up |
|---|---|---|---|
| A.1 | Standard: learning process (SN-Dikti) | | |
| A.1.1 | Lecturers hold a competence certificate | `IND-SERTIFIKASI` | T1 |
| A.1.2 | Each course has an RPS before the semester | none (gap) | T1 |
| B.1 | Standard: partnership (beyond SN-Dikti) | | |
| B.1.1 | At least one new industry MoU per year | `IND-MOU` | none (gap) |
| C.1 | Standard: laboratory safety, with its own limit: KTS mayor closed within 14 days | | |
| C.1.1 | The laboratory holds a fire drill each year | none | T1 |

- finding limits from the migration: mayor 30, minor 90, observasi 180 days; survey minimums from the migration;
- `hari-rtl` 14 working days, `hari-pemberitahuan` 7 days.

The clock stands at 1 March 2027 09:00, Jakarta. Rina Contoh is the Ketua; Gita Contoh chairs the Senat; Budi Contoh is WK1 (TI and SI report to him); Agus Contoh is Sekretaris Prodi TI; Lina Contoh is Kabag AAK and Sekretaris Prodi SI; Nina Contoh, Tono Contoh, and Dewi Contoh hold positions outside TI, SI, and LAB. Eko Contoh is an employee with no role here.

## Standards (QC-01 to QC-05, B1, B2)

| ID | Scenario | Expected |
|---|---|---|
| TQ-01 | Fajar records the standards book as a draft plan of kind standard with its standards and statements | Stored; statement A.1.1 belongs to standard A.1; its ABCD parts and the regulation it serves are shown |
| TQ-02 | A statement `A.1.3` names a standard `A.9` that the version does not have | Refused: the standard does not exist in the version |
| TQ-03 | Fajar checks the draft | Gaps listed: A.1.2 has no indicator; B.1.1 derives from nothing; C.1.1 has no indicator. No guessed link |
| TQ-04 | A.1.1 and the Renstra's S1 cite `IND-SERTIFIKASI` | One indicator: its page lists both the Renstra and the standard |
| TQ-05 | Eko tries to edit the draft | Refused: not a maintainer |
| TQ-06 | The draft is attached to a decree and submitted for signature without the Yayasan's approval named | Refused: the Yayasan's approval is required for a standards version |
| TQ-07 | The Yayasan's approval (recorded as an external decree, DEC-40) is named; the decree's change set goes to the Senat step without minutes cited | The Senat step refuses to approve without a reference to its minutes |
| TQ-08 | The Senat step approves citing minutes; the Ketua signs in Tawqi | The version is in force from the decree's effective date; the earlier version, if any, ends the day before |
| TQ-09 | The book in force is recorded as an archive version with its decree | In force from the decree's date; adoption gate not applied; gaps still listed |
| TQ-10 | A new draft revises A.1.2 and cites finding `2027-AMI-TI-01` as its reason; A.1.1 is revised without a reason | A.1.2 shows the finding; A.1.1 is listed as revised without a reason (QC-60) |
| TQ-11 | Audit year 2026/2027 has an audit whose checklist covers A.1 and B.1 only | C.1 listed: a standard not covered in the audit year |

## Audit plan and team (QC-20 to QC-22, B3)

| ID | Scenario | Expected |
|---|---|---|
| TQ-20 | Fajar drafts audit `AMI-2027` for 2026/2027 against `STANDAR-CONTOH`: TI on 15 Apr 2027 (Nina lead, Tono), SI on 16 Apr (Dewi lead, Nina), LAB on 16 Apr (Tono lead, Dewi) | Stored as a draft |
| TQ-21 | LAB has only Tono | Refused at submission: LAB is audited by one person |
| TQ-22 | Agus is put on TI's team | Refused, naming TI and Agus: he holds a position in TI |
| TQ-23 | Budi is put on TI's team | Refused, naming TI and Budi: TI reports to his position |
| TQ-24 | Lina is put on SI's team | Refused: she holds a position in SI (Sekretaris Prodi) |
| TQ-25 | A Senat member who is neither in TI nor above it is put on TI's team | Accepted: membership of the Senat is not membership of TI |
| TQ-26 | Fajar submits; Eko tries to approve | Refused: only whoever exercises the Ketua position approves |
| TQ-27 | Rina returns the plan with a note | Back to draft with the note; Fajar is notified |
| TQ-28 | Resubmitted; Rina approves on 1 Mar 2027 | Approved; one AMI activity per auditee held by the auditee's unit on its dates; each auditee's head is notified with the dates |
| TQ-29 | A plan approved on 10 Apr 2027 with TI on 15 Apr | Refused: fewer than 7 days of notice for TI |
| TQ-30 | The plan names no team decree; the team decree is later signed and named | Before: the plan shows the team without a decree. After: the decree is shown and opens |

## Checklist and self-assessment (QC-23 to QC-25, B4)

| ID | Scenario | Expected |
|---|---|---|
| TQ-40 | Fajar adds item K-01 on A.1.1, evidence from the application: complete activities of type `pelatihan` by the unit in the audit year; item K-02 on B.1.1, uploaded: "signed MoU with a partner" | Stored; K-01 names its search and parameters, K-02 its description |
| TQ-41 | An item names a search that does not exist | Refused, naming the search |
| TQ-42 | Dedi opens TI's checklist; TI has one complete `pelatihan` activity in the year and one incomplete | K-01 lists the complete one only |
| TQ-43 | Dedi answers K-01 citing the complete activity | Stored with the reference |
| TQ-44 | Dedi answers K-01 citing the incomplete activity | Refused: not among the matching records |
| TQ-45 | Dedi tries to attach a file to K-01 | Refused: this item takes records of the application only |
| TQ-46 | Dedi answers K-02 with a PDF | Stored under its hash |
| TQ-47 | SI has no matching activity for K-01; Sari submits the self-assessment | Accepted; the auditor's view of K-01 shows that no record matched |
| TQ-48 | Before the report is final, Eko reads TI's answers | Refused; Nina (auditor) and Fajar read them |
| TQ-49 | Nina marks K-02 for the visit and records outcomes: K-01 *mencapai*, K-02 *belum mencapai* | Stored with who and when |
| TQ-50 | TI's report is made final while an item has no outcome | Refused, naming the item |

## Findings, RTL, verification (QC-26 to QC-31, B5)

| ID | Scenario | Expected |
|---|---|---|
| TQ-60 | Nina records a KTS minor on TI against B.1.1 without a root cause | Refused: a nonconformity needs condition, root cause, effect, and recommendation |
| TQ-61 | Complete KTS minor, an observation with condition and recommendation, and good practice with condition only | Stored; codes `2027-AMI-TI-01`, `-02`, `-03` |
| TQ-62 | Tono (not on TI's team) records a finding on TI | Refused |
| TQ-63 | Dedi disputes `-02` with a reason; Fajar decides to keep it | The dispute and decision are kept; `-02` stands |
| TQ-64 | TI's report is made final on 15 Apr 2027 | Final; findings are read by every employee |
| TQ-65 | Dedi enters the RTL for `-01` due 1 Aug 2027 | Refused: beyond 90 days for a minor (14 Jul 2027) |
| TQ-66 | Dedi enters the RTL for `-01` due 30 Jun 2027 | A follow-up of TI's AMI activity owned by the KPS TI position, due 30 Jun |
| TQ-67 | Good practice `-03` | No RTL asked; no follow-up |
| TQ-68 | On 6 May 2027 (15 working days after the report) `-02` has no RTL | Listed as missing its RTL; Dedi is notified once |
| TQ-69 | A KTS mayor on LAB against C.1.1; its RTL due 30 days later | Refused: C.1 sets 14 days for a mayor |
| TQ-70 | Dedi closes `-01`'s follow-up citing a decree | Waiting for verification; still counted open in the findings list and in Module 5's report |
| TQ-71 | Tono tries to verify it | Refused: Nina, TI's lead auditor, verifies |
| TQ-72 | Nina returns it with a reason | Open again; the history shows close, return, and the reason |
| TQ-73 | Dedi closes it again; Nina accepts | Closed |
| TQ-74 | Nina's employment has ended when a closure waits | Fajar (`penjaminan_mutu`) may verify |
| TQ-75 | Dedi closes the observation's follow-up | Closed at once (ACT-43) |
| TQ-76 | The policy changes the minor limit to 60 days from 1 Jun 2027 | Findings of reports made final before 1 Jun keep 90; later ones get 60 |
| TQ-77 | The consolidated report of `AMI-2027` | Findings per category, unit, and standard; items per outcome; C.1 in scope with no item; good practice listed |

## Monitoring and surveys (QC-10, QC-11, QC-40 to QC-42)

| ID | Scenario | Expected |
|---|---|---|
| TQ-80 | `IND-SERTIFIKASI` 2027: target 45, TI reports 50, SI reports 30 | Monitoring shows TI *melampaui*, SI *belum mencapai* |
| TQ-81 | Fajar marks the institution's `IND-MOU` 2027 *menyimpang* without a reason | Refused |
| TQ-82 | The 2027 monev activity's report is marked final while SI's row has no analysis or follow-up | Refused, naming the row |
| TQ-83 | Analysis and a follow-up are added; the report is marked final | Accepted |
| TQ-84 | Fajar records a student survey: population 47, respondents 25 | Recorded; response rate 53% below the student minimum 60% is reported on the survey and in the cycle report; results kept |
| TQ-85 | The survey's index for the facilities aspect (3.2) is reported against `IND-KEPUASAN-SARPRAS` with target 3.5 | Shown *belum mencapai* in monitoring, citing the survey activity |
| TQ-86 | A response or a respondent identity is sent with the survey | Refused: the application stores no responses |

## RTM (QC-50 to QC-52, B6)

| ID | Scenario | Expected |
|---|---|---|
| TQ-90 | Fajar opens the RTM of 20 Jul 2027 before it is held | Live inputs: previous RTM decisions, findings of `AMI-2027` per category with status, monitoring, survey, obligations report, overdue follow-ups, standards revised and units changed since the last RTM |
| TQ-91 | The clock reaches 20 Jul 2027 | Inputs frozen; the period's computed indicators closed (Module 8) |
| TQ-92 | After the freeze a realization is corrected | The RTM still shows the value it read; the indicator page shows the correction |
| TQ-93 | The RTM decides: extend `-02`'s due date by 60 days; assign a new action citing `IND-MOU` | The extension is recorded against `-02`, beyond its category's maximum, with the RTM as basis; the action is a follow-up of the RTM with what it answers |
| TQ-94 | The auditee moves an RTL's due date outside an RTM | Allowed within the category's maximum; refused beyond it (`rtl_melewati_batas`) |
| TQ-95 | The next RTM is opened | Lists every decision of the previous RTM still open |
| TQ-96 | The RTM's minutes are not final after the type's days | The RTM is overdue (Module 5) |

## Benchmarking and cycle report (QC-61, QC-70, QC-71)

| ID | Scenario | Expected |
|---|---|---|
| TQ-100 | A benchmarking activity with no follow-up | Listed in the cycle report |
| TQ-101 | The cycle report for 2026/2027 | Per stage: standards in force and their decree; monitoring per period; `AMI-2027` with findings and closure rate; the survey with its response rate; the RTM with decisions and status; revisions. A stage without a record is listed as missing |
| TQ-102 | Every employee reads the cycle report and final audit reports | Allowed |

## Agent API and starting data (QC-72, QC-80, QC-81)

| ID | Scenario | Expected |
|---|---|---|
| TQ-110 | An agent with Fajar's token records a past audit as archive: an auditee with one auditor, a report dated 30 Apr 2025, a KTS minor with an RTL due 19 Jun 2025 | Recorded as it happened: neither the team rule, the notice, nor the RTL time is applied; the finding is open and overdue |
| TQ-111 | An agent with Eko's token records an audit | Refused (422, `bukan_pengelola_mutu`) |
| TQ-112 | An agent reads an audit, its findings, follow-ups, and the RTM's inputs | Returned with codes and references |
| TQ-113 | An agent files a suspected duplicate on two standard statements | A suspected finding of Module 8 waiting for a person to judge |
| TQ-114 | The API guide lists every endpoint the controller serves | Guide and controller agree |

## Test data

- **TQ-120** The invented book covers one fully linked and measured standard and each gap of QC-05; the audit covers each refusal of QC-20 and QC-21, both evidence kinds, each category, an RTL past its time, a closure returned at verification; the RTM has inputs from each source (QC-82).
