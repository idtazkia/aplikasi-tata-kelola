# Obligations API: guide for agents

Entering past cycles of obligations (OBL-51) and reading obligations and occurrences through the agent API. The conventions, token, error format, and workflow are those of `docs/api/kegiatan.md`: read the documents, resolve ids by lookup, show the person what you read and wait for confirmation, then submit. Writing is the administrator of organization data's; adding obligations is also allowed to whoever carries quality assurance for the institution. Another token is refused with `422` and the rule code.

## Order of entry

1. **Activities**: each past cycle (an AMI, an RTM, a survey) is an archived activity with its evidence, entered through the activities API (`POST /kegiatan` with `asal: arsip`). Keep its id.
2. **Academic calendars** signed before the application: the activity holding the scanned calendar first, then the calendar with `POST /kalender-akademik/arsip`.
3. **Obligations** come from the installation's starting list; check with `GET /kewajiban?tanggal=` that the obligation was in force on the cycle's due date.
4. Then each past occurrence with `POST /kewajiban/jatuh-tempo/arsip`. An archived activity counts as complete on its end date.

## Endpoints

| Method and path | Does |
|---|---|
| `GET /kewajiban?tanggal=` | Obligations in force on the date: code, title, source, owner, scope, schedule in words |
| `GET /kewajiban/jatuh-tempo?dari=&sampai=&unit=&status=` | Occurrences due in the range, with their state on today's date (`menunggu`, `berjalan`, `terpenuhi`, `terlambat`, `terlewat`, `ditutup`) |
| `GET /kewajiban/jatuh-tempo/{id}` | One occurrence |
| `POST /kewajiban` | `{mulai, isian}`: a new obligation in force from `mulai`. `isian` has every field of the page form; the fields of the schedule kind are required, the others null |
| `POST /kalender-akademik/arsip` | `{tahunAkademik, semester: [{semester, mulaiSemester, mulaiKuliah, uts, uas, akhirSemester}], kegiatan, ditandatangani}`: both semesters, odd then even |
| `POST /kewajiban/jatuh-tempo/arsip` | `{kode, unit, periode, tanggal, kegiatan}`: a past occurrence fulfilled by its archived activity. The obligation must be in force on `tanggal`; the activity's type and unit must be the obligation's |

## Periods

The daily job names periods as follows; archived occurrences use the same names so that the report counts them with the rest.

| Schedule | Period |
|---|---|
| Every year | `2025` |
| Every semester | `2025-S1`, `2025-S2` (January–June, July–December) |
| Every quarter | `2025-Q1` to `2025-Q4` |
| Every month | `2025-03` |
| Academic calendar | `2025/2026-ganjil`, `2025/2026-genap` |
| Every N months | The due date, `2025-04-10` |
| After another obligation | The earlier occurrence's period |
