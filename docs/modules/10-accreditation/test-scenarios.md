# Module 10: Accreditation — test scenarios

IDs are prefixed `TA`. Service tests are `SkenarioAkreditasiTest`; the API `ApiAkreditasiTest`; the pages `AkreditasiUiTest`.

## Starting point

Module 1's fabricated history, Module 8's invented chain, clock at 1 March 2027 09:00. Fajar Contoh carries `penjaminan_mutu`, Dedi Contoh heads TI, Sari Contoh heads SI, Rina Contoh is the Ketua, Eko Contoh is an employee with no role here. The accreditor is the invented `lam_contoh`.

An invented instrument `INSTRUMEN-CONTOH` (AKR-60) in `src/test/resources/akreditasi/instrumen-contoh.yaml`, highest score 4, ranks *Contoh Utama* from 300 and *Contoh Cukup* above 200:

| Indicator | Key | Weight | Items |
|---|---|---|---|
| 1.a Quality documents | met / not met | 200 | 1 (institution, search `keputusan_berlaku`), 2 (institution, outside document) |
| 2.a Certified lecturers | bands on `IND-SERTIFIKASI`: 4 from 45, 3 from 35 below 45, 2 from 20 to 30; nothing between 30 and 35 or below 20 | 100 | 3 (program, outside document) |
| 2.b Community service | rubric | 100 | 4 (program, search `kegiatan_lengkap` of `pkm`) |

The instrument without weights of TA-33 is the same text with the weights removed. Batch `CONTOH-2027-1` reviews 1 Sep 2026 to 31 Aug 2027 with the figure of 2.a for 2027, and holds the rounds of TI and SI.

## Instruments

| ID | Scenario | Expected |
|---|---|---|
| TA-01 | Fajar loads the instrument | Two criteria, three indicators, four items in order |
| TA-02 | A file with overlapping bands, an unknown search, and an item naming a missing indicator | Refused in one answer naming all three; nothing stored |
| TA-03 | The same code and version is loaded again | Refused: it exists |
| TA-04 | Item 1 is mapped to a statement of the Renstra; an unknown statement is named | Items 2, 3, 4 listed as answered by none; refused |
| TA-05 | Eko loads an instrument | Refused |
| TA-06 | A band key names an indicator Module 8 does not have | Refused, naming it |

## Evidence and readiness

| ID | Scenario | Expected |
|---|---|---|
| TA-10 | Item 1 gets a decree in force, cited once | Both rounds show it, in state *to review* |
| TA-11 | Item 4 of TI: the search suggests the complete community service activity and not the incomplete one | One suggestion; citing the incomplete one is allowed and makes the item *not final* |
| TA-12 | Dedi cites on item 4 of TI, then on item 1, then on SI's item 4 | Allowed; refused; refused |
| TA-13 | Dedi accepts; Fajar accepts an item with evidence not final; Fajar accepts one with final evidence | Refused; refused; accepted with name and time |
| TA-14 | The final report of the cited activity is replaced after acceptance | Back to *to review*, with no action on the item |
| TA-15 | A reference is added to an accepted item, and withdrawn | Back to *to review*; withdrawn again, *accepted* as before |
| TA-16 | Fajar returns an item without a note, then with one; the evidence then changes | Refused; *returned* with the note; *to review* |
| TA-17 | Absence is recorded without a reason; with a reason; with evidence cited | Refused; *absent*, counted apart from gaps; refused |
| TA-18 | A reference that does not exist, an obligation, and a malformed one are cited | Each refused |
| TA-19 | A decree that ends after acceptance; the same for a batch whose review period ended before it | The item is *not final*; unaffected: the decree is read at the end of the review period |
| TA-20 | A decree whose only reader is Dedi: Fajar cites it, then Dedi | Refused; cited |

## Score

| ID | Scenario | Expected |
|---|---|---|
| TA-30 | TI has 50 on `IND-SERTIFIKASI`, met on 1.a, 3 on the rubric | 4, 4, 3; total 375, *Contoh Utama*, labelled an estimate |
| TA-31 | SI has 32 | No score: in no band; no total, the indicator named |
| TA-32 | No figure for the period | A gap, not a zero |
| TA-33 | The instrument without weights | Scores per indicator; no total; the missing weights named |
| TA-34 | Fajar scores a band indicator by hand; a rubric with 5; a met key with 3 | Each refused |
| TA-35 | The total is exactly 200 | No rank: *above* 200 |

## Rounds

| ID | Scenario | Expected |
|---|---|---|
| TA-40 | Stages are recorded with dates; the field assessment before the desk assessment | Recorded; refused |
| TA-41 | A finding of the field assessment gets a follow-up for KPS TI | A follow-up of the stage's activity that answers the finding |
| TA-42 | The same on a stage without an activity | Refused until the stage names one |
| TA-43 | The decision of SI, then one of another accreditor, then its own is named on TI's round | Refused; refused; round closed |
| TA-44 | Evidence is cited and scored on a decided round; on an institution item while SI is undecided, and after | Refused; allowed; refused |
| TA-45 | TI is added twice to a batch; LPM is added | Refused; refused: neither a program nor the institution |

## Packages

| ID | Scenario | Expected |
|---|---|---|
| TA-50 | Export while a cited decree has no zone | Refused, naming it |
| TA-51 | Export with zones set, two items citing the same decree | One file; the index lists it under both items with the same address and hash |
| TA-52 | A restricted document | Under `terbatas/`, marked in the index |
| TA-53 | An item not accepted | In the index with its state, without its files |
| TA-54 | A second package after one document is replaced, one added, one withdrawn | The comparison lists one of each |
| TA-55 | A zone is set without a reason for `terbatas`, or `publik` without the confirmation | Refused |
| TA-56 | Eko downloads a package | Refused |

## API and pages

| ID | Scenario | Expected |
|---|---|---|
| TA-70 | An agent with Fajar's token loads an instrument, opens an archive batch and round, cites evidence, records stages and a finding | Recorded |
| TA-71 | An agent reads a round's readiness and score | Returned with states and references |
| TA-72 | An agent with Eko's token cites evidence | 422 |
| TA-73 | The guide lists every endpoint | Agree |
| TA-74 | In the browser: Dedi cites, Fajar accepts, scores, sets zones, exports | The round's page shows the item accepted and the package |
