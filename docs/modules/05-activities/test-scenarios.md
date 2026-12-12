# Module 5: Activities and evidence — test scenarios

Written after the design and before the code. Each scenario states what a user does and what the application must answer; it names no tables or classes. IDs are prefixed `TG` (test, keGiatan). The service tests are `SkenarioKegiatanTest`, one test per scenario named after its ID; the API is tested by `ApiKegiatanTest` over HTTP with a token; the pages by `KegiatanUiTest` for what a page adds: registering, attaching and marking final, the artefact checklist, an internal document with several signers, and follow-ups. Module 4's tests run unchanged against the shared signing pipeline (design A5).

## Starting point

Module 1's fabricated history, Module 3's sample code lists, and Module 4's starting point. Added for this module, by change sets in the history file dated 1 Jan 2027:

- heads of units (ORG-07d): LPM → Kepala LPM, SI → Koordinator Program Studi SI, Laboratorium → Kepala Laboratorium, SDM → Kepala Bagian SDM; the Perpustakaan has no head recorded;
- Tawqi codes `lpm` (Kepala LPM) and `sekprodi.si` (Sekretaris Program Studi SI).

Activity types and artefact kinds are the ACT-12 list, loaded as an installation would. The clock stands at 11 January 2027 09:00, Jakarta.

| Person | Positions on the scenario dates |
|---|---|
| Rina Contoh | Ketua (`ketua`) |
| Budi Contoh | Wakil Ketua I (`wk1`) |
| Sari Contoh | Wakil Ketua II (`wk2`); Plt Koordinator Program Studi SI (`kaprodi.si`) |
| Lina Contoh | Sekretaris Program Studi SI (`sekprodi.si`) |
| Fajar Contoh | Kepala LPM (`lpm`) |
| Dewi Contoh | Sekretaris LPM |
| Wati Contoh | Kepala Bagian SDM; administrator of organization data |
| Joko Contoh | Kepala Laboratorium; Kepala Perpustakaan |
| Tono Contoh | Employee without a position; granted recorder of LPM in TG-03 |
| Eko Contoh | Employee without a position, no grant |

## Head of a unit (ORG-07d)

| ID | Scenario | Expected |
|---|---|---|
| TG-01 | The head of LPM, of SI, and of the Perpustakaan are asked for 11 Jan 2027 | Kepala LPM (Fajar); Koordinator Program Studi SI (Sari, Plt); none for the Perpustakaan |
| TG-02 | A change set names Sekretaris LPM head of LPM from 1 Feb 2027 without ending Kepala LPM's; then one names Kepala Laboratorium head of SI | Refused: LPM would have two heads; refused: the position does not belong to SI |

## Recording rights (R2)

| ID | Scenario | Expected |
|---|---|---|
| TG-03 | The system administrator grants Tono recorder of LPM with reason "Staf administrasi LPM"; then without a reason | Granted, listed with who and when; refused: a reason is required |
| TG-04 | Tono registers an activity of LPM; then one of SI. Dewi registers one of LPM. Eko registers one of LPM | Allowed; refused for SI (no right on that unit); Dewi allowed (a position in the unit); Eko refused |
| TG-05 | Budi (Wakil Ketua I, unit STMIK) registers an activity of SI | Allowed: a position in an ancestor unit |
| TG-06 | Tono's grant is revoked with a reason; Tono adds evidence to the activity of TG-04 | Refused; the revocation is in the grant's history |

## The activity (ACT-01 to ACT-05)

| ID | Scenario | Expected |
|---|---|---|
| TG-10 | Dewi registers "Rapat Tinjauan Manajemen 2027" of LPM, type RTM, 20 Jan 2027, Ruang Rapat, luring, person in charge Fajar, participants Rina, Budi, Sari, external source kind `undangan` "Undangan Ketua" | Registered, status planned; required artefacts undangan, daftar hadir, notulen, berita acara, each missing; no follow-up expected yet since it has not been held |
| TG-11 | Dewi registers a benchmarking activity of LPM dated 8 Jan 2027 without a reason; then with reason "Baru tercatat sesudah kunjungan" | Refused: registered after its start, a reason is required; registered, listed as late |
| TG-12 | An activity is registered with no source | Registered; listed among activities without a source |
| TG-13 | The date of TG-10 is moved to 22 Jan 2027 | Changed; no correction record needed while planned |
| TG-14 | On 23 Jan 2027 its unit is changed directly; then through a correction with reason "Salah unit penyelenggara" | Refused without a correction; corrected, with old and new value, who, when, why |
| TG-15 | The activity type RTM drops berita acara on 1 Feb 2027; an RTM registered on 2 Feb and the activity of TG-10 are opened | The new one requires three artefacts; TG-10 keeps four |
| TG-16 | An activity is cancelled with reason "Ditunda ke semester depan"; then without a reason | Cancelled, its evidence kept, excluded from completeness lists; refused without a reason |
| TG-17 | Status of TG-10 asked on 21 Jan and on 22 Jan 2027 | Planned; held. Nothing was written between the two |
| TG-18 | The administrator retires artefact kind `rekaman` on 31 Jan 2027; then tries to reuse the code for "Rekaman Video" | Not offered for activities registered after; refused: a code is never reused |

## Evidence (ACT-20 to ACT-23, ACT-82)

| ID | Scenario | Expected |
|---|---|---|
| TG-20 | Dewi attaches a PDF as the notulen of TG-10, as draft | Attached, draft; hash, name, size, who and when recorded; the artefact still counts as missing |
| TG-21 | Dewi marks it final without content; then with date 22 Jan 2027 and summary "Tinjauan hasil AMI dan survei kepuasan" | Refused: date and summary are required; final, the notulen artefact counts |
| TG-22 | A corrected notulen is attached as superseding TG-21's | The new one is the evidence counted; the earlier is shown as superseded; neither can be deleted, and the earlier's file cannot be changed |
| TG-23 | A second file supersedes the notulen of TG-21, which TG-22 already superseded | Refused: a superseded evidence cannot be superseded twice |
| TG-24 | A photo is attached as `foto` of a benchmarking activity | Final at once; no content asked |
| TG-25 | A file of a type not accepted (an executable) is attached | Refused, naming the accepted types |
| TG-26 | The same PDF is attached to two activities | Two evidence records, one stored file; both show the same hash |
| TG-27 | Decree `001/SK-KET/KP/STMIK-TZK/2027` (Module 4, set and signed) is attached to an activity by reference; then a draft decree | Final, content taken from the decree; the draft decree is attached but counts as not final |
| TG-28 | The decree of TG-27 is revoked by a later decree | Its evidence no longer counts as final, without anyone touching the evidence |
| TG-29 | An incoming letter of the agenda is attached as `surat_masuk` by reference | Final; nothing uploaded (an agenda entry holds no file); the record shows its agenda number, sender, and subject |

## Completeness and deadlines (ACT-30, ACT-31)

| ID | Scenario | Expected |
|---|---|---|
| TG-30 | TG-10 held 22 Jan 2027 has final undangan, daftar hadir, notulen; berita acara missing; the clock moves to 29 Jan and the daily check runs | Not complete on 29 Jan (day 7, within the deadline); nobody notified |
| TG-31 | The clock moves to 30 Jan and the check runs twice | Overdue; Fajar (Kepala LPM) notified once, with a link to the activity; the administrator's list shows it |
| TG-32 | Fajar is absent 30 Jan with a Plh, Dewi | Dewi is notified, as the person exercising the head position that day |
| TG-33 | An activity of the Perpustakaan becomes overdue | Nobody receives the overdue notice; an error naming the Perpustakaan is logged and the administrator is notified that the unit has no head |
| TG-34 | The berita acara is attached final on 31 Jan | Complete; leaves the overdue list |

## Internal documents (ACT-70 to ACT-76)

| ID | Scenario | Expected |
|---|---|---|
| TG-40 | Dewi drafts the berita acara of TG-10 as internal, issuer Kepala LPM, classification PM, signers Kepala LPM, Plt Koordinator Program Studi SI, Ketua; previews | Preview with the generic letterhead, a draft mark, three signature blocks with names and titles as of the preview date (Sari printed "Plt."), each box large enough for the QR code |
| TG-41 | Dewi submits it | Number `001/BA-LPM/PM/STMIK-TZK/2027` reserved; Tawqi received one `ANY_ORDER` document with three signers `lpm`, `kaprodi.si`, `ketua`, each box within its page; status waiting |
| TG-42 | Sari signs in Tawqi; the document page is opened | Shows Sari signed with the time, Fajar and Rina waiting; no webhook was sent |
| TG-43 | Rina and Fajar sign; the webhook arrives | The document is signed; the number is set with the signed file; a final berita acara evidence of TG-10 appears with the document as its content |
| TG-44 | A second berita acara is submitted; Fajar rejects it with reason "Peserta kurang" | Number cancelled with that reason; the document back to draft for all; Sari's earlier signature not kept |
| TG-45 | A submitted document whose signer Sari's Plt holding ends before she signs (Tawqi reports `HOLDER_ENDED`); a new Kaprodi SI is appointed | Resubmitted to the new holder with the same number, re-rendered with the new name; every signer asked again |
| TG-45b | The same, but Tawqi ends the holding before anyone is appointed | The outcome is accepted; the document waits with its number, the page says why, Dewi is told. After the successor is appointed here and in Tawqi, the scheduled check sends it again with the same number |
| TG-45c | A change set ending Sari's holding of Koordinator Program Studi SI is opened while that document waits | Its page lists the document as one to be sent again to the new holder; a change set ending another holding lists nothing |
| TG-46 | Dewi drafts a surat tugas signed by a Plh of the Ketua; then an undangan signed by the same Plh | Without the Plh in Tawqi: refused, no number taken. With the Plh in Tawqi, activated: both submitted with `acting` true, printed "Plh. Ketua" with the Plh's name |
| TG-47 | A document is drafted with signer Sekretaris LPM, which has no Tawqi code | Refused at submission, naming the position |
| TG-48 | A notulen is issued with two signers | Signed without a number: notulen are not numbered |
| TG-49 | A signed surat tugas is revoked with reason "Salah nama petugas" | Revoked in Tawqi with that reason; its evidence marked revoked and no longer counted |
| TG-50 | A waiting document is withdrawn | Refused: it ends by signature or rejection |
| TG-51 | A berita acara with an external assessor is recorded as for the government: the wet-signed scan attached | Evidence with content entered; no Tawqi submission, no number taken |

## Follow-ups (ACT-40 to ACT-43)

| ID | Scenario | Expected |
|---|---|---|
| TG-55 | Two follow-ups are recorded on TG-10: "Revisi SOP layanan akademik" owned by Wakil Ketua I, due 31 Mar 2027; "Survei kepuasan dosen" owned by Kepala LPM, due 28 Feb 2027 | Listed on the activity and in the owners' lists; TG-10 no longer counted among RTMs without follow-ups |
| TG-56 | Budi closes the first with note "SOP direvisi" and a reference to the controlled-document revision; then Eko tries to close the second | Closed, with who, when, note, and reference; refused for Eko |
| TG-57 | Wakil Ketua I changes holder on 1 Mar 2027; a follow-up owned by Wakil Ketua I and still open | Shown to the new holder, who can close it; Budi no longer can |
| TG-58 | On 1 Mar 2027 the second is past due; the check runs twice | Fajar notified once; listed as past due |
| TG-59 | The first is reopened with reason "SOP belum disahkan"; then without a reason | Reopened, history shows close and reopen; refused without a reason |
| TG-60 | A follow-up is closed without a reference | Refused: closing cites what carried it out |

## Readers (ACT-51, R3)

| ID | Scenario | Expected |
|---|---|---|
| TG-65 | Eko opens TG-10 and its notulen file | Sees the record, sources, completeness, follow-ups; the file answers not found |
| TG-66 | Budi (a participant) and Fajar (person in charge) open the notulen file | Served |
| TG-67 | Lina (Sekretaris Program Studi SI) opens an SI activity's evidence, then the laboratory's; Joko (an LPM official) opens SI's | Served for her unit; not found for the laboratory; served for Joko, since the LPM carries quality assurance for the institution (ACT-51, Module 1 ORG-09e) |
| TG-68 | Dewi saves a draft *berita acara* on TG-10; Dewi, then Eko, open its page, its preview, and its file | Dewi reads the preview; Eko sees the page's record without the link, and the preview and the file answer not found |

## Reports and references (ACT-50, ACT-53)

| ID | Scenario | Expected |
|---|---|---|
| TG-70 | The report for LPM, January 2027 | Lists exactly: without a source (TG-12), registered late (TG-11), overdue (TG-31 until 31 Jan), evidence in draft, follow-ups past due, held RTM/AMI/assessments without follow-ups |
| TG-71 | Activities of type RTM held by LPM in 2027 with all artefacts final are looked up | TG-10 found after TG-34, not before |
| TG-72 | The state of `kegiatan:`, `bukti:`, `tindak_lanjut:`, `keputusan:` references is asked; then of a reference to a record that does not exist | Each with title and current state; the unknown one is an error, not an empty answer |

## The agent API (ACT-80 to ACT-83)

| ID | Scenario | Expected |
|---|---|---|
| TG-80 | Dewi creates a token "Claude di laptop" valid 30 days; then one valid longer than allowed | The secret shown once, the list shows name and end date only; refused beyond the maximum |
| TG-81 | With the token: look up unit "LPM", activity type RTM, register an activity, upload a notulen with its content, mark it final | Each answers as the pages would; the audit trail shows Dewi and "Claude di laptop" |
| TG-82 | A request without a token, with an unknown token, with a revoked token, with an expired token | Unauthorized, each; nothing recorded |
| TG-83 | With Tono's token after his grant is revoked, an activity of LPM is registered | Refused with rule code and message as JSON; the token still works for reading |
| TG-84 | The API registers an activity with `asal = arsip`, start date 3 Jul 2024, using Dewi's token; then Wati's | Refused for Dewi: only the administrator enters the archive; accepted for Wati, no lateness reason needed |
| TG-85 | A request misses a required field; then submits a refused change | `400` naming the field; `422` with the rule code and message |
| TG-86 | Every endpoint of the module is compared with the agent guide | Each endpoint appears in `docs/api/kegiatan.md`; the test fails otherwise |
