# Module 4: Decrees — test scenarios

Written after the design and before the code. Each scenario states what a user does and what the application must answer; it names no tables or classes. IDs are prefixed `TK` (test, Keputusan). The service tests are `SkenarioKeputusanTest`, one test per scenario named after its ID; the pages are tested by `KeputusanUiTest` for what a page adds: drafting with its preview, submitting, the waiting and signed states, a decree hidden from a non-reader, and the reconciliation list.

## Starting point

Module 1's fabricated history and Module 3's sample code lists are imported. The stand-in Tawqi (design section 9) knows the positions with a Tawqi code in the history; unless a scenario says otherwise, each has today's holder from the history, activated. The clock stands at 11 January 2027 09:00, Jakarta.

Persons used below, all invented:

| Person | Positions on the scenario dates |
|---|---|
| Rina Contoh | Ketua (Tawqi code `ketua`) |
| Budi Contoh | Wakil Ketua I (`wk1`) |
| Sari Contoh | Wakil Ketua II (`wk2`); Plt Koordinator Program Studi SI (`kaprodi.si`) |
| Gita Contoh | Ketua Senat (no Tawqi code) |
| Hadi Contoh | Ketua Yayasan Tazkia Cendekia; no account |
| Wati Contoh | Kepala Bagian SDM; administrator of organization data |
| Joko Contoh | Kepala Laboratorium; Kepala Perpustakaan |
| Nina Contoh | Kepala Bagian APK |
| Eko Contoh | Employee without a position |

Joko has held Kepala Perpustakaan concurrently since March 2026, after Maya resigned; Nina Contoh (Kepala Bagian APK) is another employee.

## Drafting

| ID | Scenario | Expected |
|---|---|---|
| TK-01 | Wati drafts a decree of the Ketua, classification KP, subject "Penunjukan Koordinator Laboratorium Komputer", three considerations, two legal bases, three clauses, three copies, readers: all employees | A draft with no number and no date. The preview PDF carries the generic letterhead, a draft mark, and clauses labelled KESATU, KEDUA, KETIGA |
| TK-02 | The third clause is moved to the top | Labels follow the new order: the moved clause is KESATU; no two clauses share a label |
| TK-03 | The draft is submitted with no readers; then a decree of the Senate is submitted | Refused: readers must be chosen; refused: the Ketua Senat position has no Tawqi code |

## Setting and signing

| ID | Scenario | Expected |
|---|---|---|
| TK-10 | Wati submits the decree of TK-01 | Number `001/SK-KET/KP/STMIK-TZK/2027` reserved; date set 11 Jan 2027; signer Rina Contoh as Ketua; status waiting for signature. Tawqi received one document for `ketua`, external reference ending `:1`, signature box on the page where the signature block lies and within the page. The unsigned PDF is not offered as the decree |
| TK-11 | Tawqi signs it | The decree is set; its number is `ditetapkan` with the signed file, byte-identical to the PDF Tawqi serves |
| TK-12 | The same webhook delivery arrives twice; then a webhook with a wrong signature | Handled once; refused with no change |
| TK-13 | Rina rejects a submitted decree in Tawqi with reason "Tanggal salah"; Wati submits it again | The number is cancelled with that reason; the draft shows the reason; resubmission takes `002` |
| TK-14 | Tawqi reports the request rejected because the holder's term ended | Submitted again, to the position's next holder, with the same number and a new external reference |
| TK-15 | Tawqi answers 503 on submission; Wati sends again; on another decree Wati withdraws after the failure | The number stays reserved and the failure is shown; the second send succeeds with the same external reference; withdrawal cancels the number with reason "pengiriman ke Tawqi gagal" |
| TK-16 | Tawqi signs but its webhook never arrives; the polling interval passes | The poll finds the decree signed and sets it, as in TK-11 |
| TK-17 | Rina has not activated in Tawqi; then Tawqi reports no holder in term for `ketua` | Both submissions refused, each saying why; no number allocated |
| TK-18 | Rina is recorded absent 18–22 Jan with Budi as Plh Ketua; on 20 Jan a decree is submitted. Later Rina's holding ends and Budi becomes Plt Ketua; a decree is submitted | First refused: a Plh signs no decree, naming Rina and her absence. Second submitted, signer Budi Contoh as Plt. Ketua |

## Decisions as data

| ID | Scenario | Expected |
|---|---|---|
| TK-19 | A decree with a landscape attachment of two pages and a rotated one, submitted and resubmitted to a new signer; a locked file, a form, a broken file; attachments above the size limit | One PDF: decree, then the attachment pages in order, each naming the decree, number and date; the signature box is on the decree; the resubmission holds them too; refused when added; refused on submission, no number taken |
| TK-20 | A route for appointing and ending the Kepala Perpustakaan: proposed by Wakil Ketua II, decided by the Ketua. Wati drafts a decree carrying a change set that ends Joko's holding and appoints Nina from 15 Jan 2027 to 31 Jan 2031; submits it; Sari approves the proposal; Tawqi signs | After Sari's approval the decree is ready and is submitted to Rina, who cannot decide the step in the application; after the signature Nina holds the position from 15 Jan 2027 and Joko until 14 Jan, Rina's step is recorded as decided with the Tawqi document code, and the holding's basis is the decree, not text |
| TK-21 | As TK-20, but Rina rejects in Tawqi with reason "Ejaan nama salah" | The change set returns to draft with the reason; Joko still holds the position; resubmission starts a new round |
| TK-22 | A decree carrying a change set that ends Budi's holding and appoints Agus as Wakil Ketua I from 1 Feb 2027 (route: Ketua proposes, Ketua Senat considers, Ketua Yayasan decides). Rina, Gita approve; Wati records Hadi's decision with the Foundation's letter as reference | The change set is approved but not enacted: Budi still holds the position. After Tawqi signs, Agus holds it from the decree's effective date |
| TK-23 | A decree whose change set is still on its route is submitted for signing | Refused: its changes are not yet approved |
| TK-24 | A decree adopts a new controlled document "SOP Audit Mutu Internal", classification PM; Tawqi signs | `SOP-PM-01 rev 00`, put in force by the decree's number |

## Amendment, revocation, validity

| ID | Scenario | Expected |
|---|---|---|
| TK-30 | Decree B, effective 1 Feb 2027, revokes decree A; both signed | A is in force on 31 Jan and not on 1 Feb; A shows it was revoked by B; A's Tawqi document is revoked with B's number in the reason |
| TK-31 | Decree C amends clause KEDUA of A | A stays in force and shows clause KEDUA amended by C |
| TK-32 | A draft cites the revoked A as legal basis; another cites C | A warning names A as not in force; C is shown as a link |
| TK-33 | A decree effective 1 Jan 2027 ends 31 Jan 2027; the warning period is 14 days | Not listed on 16 Jan; listed on 17 Jan |
| TK-34 | After TK-30, B revokes the decree that appointed Joko (TK-20) | Nina's holding is listed as resting on a decree no longer in force; it is not ended |
| TK-35 | A draft amends itself; another amends a decree dated after it | Both refused |

## Readers

| ID | Scenario | Expected |
|---|---|---|
| TK-40 | A signed decree whose readers are the position Koordinator Program Studi SI and whose change set names Joko and Nina | Sari (Plt of that position), Joko and Nina (named), Rina (signer), and Wati (administrator) read it; Eko does not see it in the list or a search, and its page and PDF answer "not found" |
| TK-41 | Readers: the SI study program unit; Dedi is appointed Koordinator in March, replacing Sari | From the appointment Dedi reads it and Sari no longer does |
| TK-42 | Wati widens TK-40's readers to all employees with reason "Diumumkan pada rapat dosen" | Eko reads it; the widening is recorded with Wati and the reason; there is no way to remove a reader |

## Drafting by units and review

Lina Contoh exercises Sekretaris Program Studi SI and drafts for that unit.

| ID | Scenario | Expected |
|---|---|---|
| TK-80 | Lina drafts for the SI study program and edits it; Eko opens it; Lina drafts for another unit, and for none | Hers is made; Eko gets "not found"; the others refused |
| TK-81 | Lina names Wakil Ketua I and Kepala LPM as reviewers and the Ketua Senat for consideration, and sends it | Locked; Budi and Fajar are told and have it on their home page; Gita does not yet; nobody can edit it |
| TK-82 | Budi and Fajar approve, then Gita records the Senate's consideration, first without minutes | Gita's turn comes after the second approval; without minutes refused; then the review is finished and Wati's home page says so. Wati submits it without a reason and Tawqi signs it |
| TK-83 | Fajar returns it with a comment; Lina corrects it and sends it again | Draft again with the comment and who wrote it; Budi's approval of the first round does not count in the second; both rounds shown |
| TK-84 | Returned without a comment; decided by someone who does not exercise the position, twice, or before its turn | Refused |
| TK-85 | Sent without reviewers; with a reviewer position that only the sender exercises; with a vacant one | Refused |
| TK-86 | Wati submits a unit's draft without review; a draft of no unit without a reason, then with one | Refused; refused; submitted, the reason kept |
| TK-87 | Lina takes a decree back from review, then Wati one whose review is finished; without a reason | Drafts again, needing a new round; refused |
| TK-88 | The signer rejects a reviewed decree | Draft again; submission refused until a new review |
| TK-89 | Readers chosen for a decree under review; reviewers after it is set | Chosen readers do not see it until it is sent to the signer; the persons who reviewed it still read it |

## External decrees and the archive

| ID | Scenario | Expected |
|---|---|---|
| TK-50 | Wati records a decree of Yayasan Tazkia Cendekia, number "012/SK/YTC/I/2027", creating the position Sekretaris Yayasan and appointing Rudi Contoh (external), with its scan and a change set on the record-only route (which takes only Foundation facts, ORG-25g) | Recorded with agenda number `M-2027-001`; the change set is enacted on recording, its basis the recorded decree |
| TK-51 | Wati imports an archive of three decrees: two of 2024 (one revoking the other), one of 2026 with full text | Recorded as hand-signed archive decrees; numbers linked to the register archive; the revocation imported; the 2026 decree shows its clauses |
| TK-52 | A Module 1 change set cites `003/SK-KET/STMIK-TZK/II/2024` as text; Wati confirms the match; another candidate is rejected | The confirmed change set's basis links the decree; the rejected one keeps its text |
| TK-53 | An archive whose YAML names a scan missing from the zip | Nothing imported; the missing file is named |

## Reconciling and per person

| ID | Scenario | Expected |
|---|---|---|
| TK-60 | In the stand-in Tawqi: `wk1` held by Eko; `kaprodi.si` with no holder; `kaprodi.ti` held by Dedi, not activated; a code `bendahara` unknown here | Listed with the dangerous case first: `wk1` held in Tawqi by someone else than Budi; `kaprodi.si` with Sari here and nobody in Tawqi; `kaprodi.ti` waiting for activation; `bendahara` a code mismatch |
| TK-61 | Nina's assignments, read by Wati and by Eko | Wati sees the appointment of TK-20 with number, date, and term; Eko sees no assignment from a decree he may not read |

## Pushing holders to Tawqi (tawqi-integration.md, P1 to P8)

Clock at 11 January 2027. Nina Contoh is appointed Koordinator Program Studi SI from 11 January 2027 to 31 January 2031, after the Plt of Sari ends; her appointment document is recorded on the page.

| ID | Scenario | Expected |
|---|---|---|
| TP-01 | The run, before anyone confirms the email | Nothing sent; the holding is listed as incomplete, naming the confirmation; Wati is told once over two runs |
| TP-02 | Wati confirms the email; the run, twice | One appointment, `acting` false, with the decree's number, date, PDF, term, NIP, and the name with titles; Tawqi's id kept; nothing more on the second run. With a decree issued here, its own number, date and signed PDF are sent and no letter is accepted |
| TP-03 | The Plt holding of Sari, which has no last day and no decree | Incomplete, naming the document and the last day |
| TP-04 | The Ketua is absent 11 to 20 January with Budi as Plh; Wati records the letter and confirms the email | Incomplete before the letter; then appointed with `acting` true beside Rina |
| TP-05 | A Plh for one day | Incomplete: Tawqi does not accept a term of one day |
| TP-06 | Nina, sent, is ended on 1 March 2027 and Eko appointed from that day, recorded on 1 February | Eko waits; nothing is ended before 1 March; on 1 March Nina is ended with the change set as reason, then Eko appointed |
| TP-07 | Tawqi refuses with an overlap; the run again; the letter is replaced; the run again | Tawqi's text shown; not sent again; sent after the replacement |
| TP-08 | Tawqi is unreachable; then reachable | The run reports the failure and marks no holding as refused; the next run sends |
| TP-09 | The credential is refused (`401`) | As TP-08 |
| TP-10 | The NIP of Nina is corrected after sending | Identifiers sent with the correction's reason |
| TP-11 | A second Plh period of Budi with the letter of the first | Refused: that letter already appointed another term |
| TP-12 | Nina is ended on Tawqi's admin pages for an emergency; the run; Wati asks to send again | The change is listed with its reason; the run does not appoint again; the request does |
| TP-13 | A surat tugas signed by the Plh of the Ketua (TG-46); a decree of the Ketua during the same days | Submitted with `acting` true and printed "Plh. Ketua"; the decree is refused (DEC-12) |
| TP-14 | The check of DEC-51 while the Ketua is absent: Plh in both; then Plh missing in Tawqi | No mismatch, the absent Ketua included; the Plh listed as not appointed |
| TP-15 | `tetapkan_kode_tawqi` on Ketua Senat; on a code held by another position; on a code already used in Tawqi | Set; refused; refused |
| TP-16 | The page, in the browser, by Wati: letter, confirmation, run; by Eko | The holding becomes sent; refused to Eko |

## Audit

| ID | Scenario | Expected |
|---|---|---|
| TK-70 | Drafting, submitting, a signature, a rejection, a revocation, an import, a widening of readers | Each in the audit trail with its actor and capacity; outcomes from Tawqi recorded with their delivery ID |

## Coverage

| Requirement | Scenarios |
|---|---|
| DEC-01, DEC-03 | TK-01, TK-02 |
| DEC-02 | TK-10, TK-18 |
| DEC-04 | TK-11 |
| DEC-10, DEC-11 | TK-03, TK-10, TK-17 |
| DEC-12 | TK-18 |
| DEC-13 | TK-10 |
| DEC-14 | TK-11 to TK-14, TK-16 |
| DEC-15 | TK-15 |
| DEC-16 | TK-30 |
| DEC-17 | TK-01, TK-10 |
| DEC-20 | TK-30, TK-31, TK-35 |
| DEC-21 | TK-32 |
| DEC-22 | TK-30 |
| DEC-23 | TK-33 |
| DEC-30, DEC-31 | TK-20 to TK-24 |
| DEC-32 | TK-34 |
| DEC-33 | TK-61 |
| DEC-40 | TK-50 |
| DEC-41 | TK-51 to TK-53 |
| DEC-50, DEC-53 | TK-03, TK-40 to TK-42 |
| DEC-51 | TK-60, TP-01 to TP-16 |
| DEC-52 | TK-70 |
