# Module 13: User interface — test scenarios

IDs are prefixed `TU`. People are those of the earlier modules: Rina (Ketua), Budi (Wakil Ketua I), Sari (head of SI), Fajar (head of LPM, which carries quality assurance), Wati (administrator of organization data), a system administrator, and an employee without a position.

## Step 1: roles, permissions, menu

| ID | Requirement | Scenario | Expected |
|---|---|---|---|
| TU-01 | UI-01 | The roles of each person above on one date | As in the table of the design, section 1 |
| TU-02 | UI-01 | The Ketua is absent and Budi is Plh; the day after the absence | Budi has `ketua` during the absence, Rina has not; the reverse afterwards |
| TU-03 | UI-01 | The chair of the Senate, whose position belongs to the institution's unit without a reporting line | Not `wakil_ketua` |
| TU-04 | UI-01 | The function quality assurance is assigned by a change set; the day before, the day itself | The role begins on the effective date |
| TU-05 | UI-03 | The table after migration against the matrix | Every mark gives the permission, every bold cell the menu entry |
| TU-06 | UI-09 | Every page address, opened as an employee | 200, or 403 where the matrix has "–"; no address without a rule |
| TU-07 | UI-09 | The same action through page and API without the permission | Page 403 with the permission's name; API 403 `izin_kurang`; the log names account and permission |
| TU-08 | UI-09 | A head of a unit acts on another unit's record | Refused by the record's rule, as before |
| TU-10 | UI-04, UI-08 | The system administrator sets a cell to `boleh`, then `menu`, then `–` | The role's holder: page opens; entry appears; 403. One audit entry per change, with before and after |
| TU-11 | UI-07 | Take `KELOLA_PERAN` from `admin_sistem` | Refused |
| TU-12 | UI-09a | Take a permission from the last role that has it | Refused, naming the permission |
| TU-13 | UI-04 | Two administrators change the same permission from the same starting value | The second is refused with the permission's name; nothing of that form is saved |
| TU-14 | UI-04 | Anyone else opens or posts to the page | 403 |
| TU-15 | UI-09a | Start with an unknown permission in the table; with a permission of no role; with `di_menu` on a permission without an address | The application does not start; the message names it |
| TU-20 | UI-05 | The menu of each person in the mockup's table | The same entries as in the accepted mockup |
| TU-21 | UI-05 | The Ketua's menu | Without *Susun keputusan* and *Daftarkan kegiatan*; both pages open |
| TU-22 | UI-06 | Nobody carries quality assurance; then somebody does | Its entries are in Wati's menu; then they are not. The pages open in both cases |
| TU-23 | UI-10 | A group without entries | Not shown |
| TU-24 | UI-13 | The six forms of defect 5 opened by a person who may not save them | 403 or the record rule's refusal on opening |
| TU-25 | UI-04 | Browser: read the table and change a permission, at 1280 and 360 pixels | Saved; no horizontal scrolling of the page; no errors |

## Step 2: to-do list, search, narrow screens

| ID | Requirement | Scenario | Expected |
|---|---|---|---|
| TU-30 | UI-11 | The list filtered by approval, by obligation | Only these; the count of each filter is the number of its lines |
| TU-31 | UI-11 | `/persetujuan` and `/kewajiban/saya` | Lead to the filter |
| TU-32 | UI-12 | Sari submits the yearly plan of her unit; it is approved | In the list of the parent unit's head, who is notified; gone after the decision |
| TU-33 | UI-12 | An indicator's period ends without a value | In the list of the person in charge until the value is entered |
| TU-40 | UI-16 | Search a name, a decree's subject, a number, an activity | Found, by kind, linking to the record |
| TU-41 | UI-16 | Search words of a decree one may not read, a closed letter, another unit's draft | Nothing found |
| TU-42 | UI-16 | Search characters that mean something in SQL (`%`, `_`, `'`) | Taken literally |
| TU-43 | UI-14 | An employee without a unit to record for opens *Kegiatan*; a recorder does | Own activities with a switch; all activities |
| TU-44 | UI-15 | The four decision pages at 360 pixels | Complete, without horizontal scrolling; a decision can be given |

## Step 3: summary and closing

| ID | Requirement | Scenario | Expected |
|---|---|---|---|
| TU-50 | UI-30 | Audit of SI: report, finding, corrective plan, read by each person above and by the team | Open to SI's officials and recorders, the units above, the team, Ketua, Wakil Ketua, quality assurance, the administrator; 404 for others |
| TU-51 | UI-31 | The same finding sought by an employee through lists, search, follow-ups, calendar, notifications, API | Its text appears nowhere |
| TU-52 | UI-30 | The owner of a follow-up from another unit | Reads that finding, not the rest of the report |
| TU-53 | UI-32 | A page that refers to a closed record | Kind and number, no link |
| TU-54 | UI-34 | SI gets another head | The new head reads the earlier audit; the former one, now without a position, does not |
| TU-55 | UI-33 | Standards, plans, indicators, results, survey results as an employee | Open |
| TU-56 | UI-35, UI-36 | Package titles; readiness, score, assessors' findings | As the requirement lists |
| TU-60 | UI-20 | *Ringkasan kinerja* of a year, as an employee | The figures equal those of the reports they come from |
| TU-61 | UI-21 | The page's text | No finding's text, no name, no survey result below the respondent limit |

## Step 4: structure of pages and theme

| ID | Requirement | Scenario | Expected |
|---|---|---|---|
| TU-70 | UI-41 | A list of 60 rows, filtered to 30, second page | Rows 26 to 30 of 30; the filter kept; page 0 answers 404 |
| TU-71 | UI-42 | A procedure's page opened by a person who may carry it out, one who may not, and with an unknown name | The form; 403; 404. The second sees no link to it |
| TU-72 | UI-43 | A form with a value the application refuses | The form again, with the reason and everything typed |
| TU-73 | UI-42 | A choice that needs other fields | Those fields appear; hidden ones are not sent |
| TU-74 | UI-45 | The sign-in page with the example theme | Its colour wins over the application's; the address of `tema.css` carries a hash and may be kept for a year |
| TU-75 | UI-45 | The names of `07-redesign.md` and the stylesheet | Every name exists; everything is in the layer `dasar`; no template styles itself |
| TU-76 | UI-45 | Start with a theme directory without `tema.css`, or without `ikon.svg` | The application does not start; the message names the file and the directory |
| TU-77 | UI-46 | Every page whose address carries an id, opened with one that does not exist | 404, never an error of the application |
| TU-78 | UI-47 | Participants of an activity ticked with and without the search, then a refused form | The names chosen are shown; Enter in the search sends nothing; after the refusal they are still ticked |
| TU-79 | UI-48 | Counts of the plan findings, the obligation report, the yearly summary, and the accreditation list, each opened | The list has as many rows as the count; an employee who may not read audit findings sees the count without a link |
