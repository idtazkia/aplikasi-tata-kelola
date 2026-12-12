# Module 12: Home page — design

Package `beranda`; no tables.

**Two interfaces, implemented by the modules.** `SumberTugas` (to-do) and `SumberAcara` (calendar) are in the shared package. Each module implements them in a class `Beranda…` that reads its own tables; Spring collects the implementations. The home page depends on the interfaces only, and no module depends on the home page. A new module appears on the home page by adding its own implementation.

**Order and wording** are in one place (`DaftarTugas`): a source gives a title, a reason, a date or none, and a page. `DaftarTugas` derives the group (`terlambat`, `hari_ini`, `menunggu`, `mendatang`) and the days left.

**An activity registered for an obligation** is known to two modules. In the list both lead to the activity's page, and the more urgent of the two stays. In the calendar the obligation's entry names the activity's page it replaces (`menggantikan`).

**Planned obligations.** Module 7 stores an occurrence only when its lead time is reached, so a June audit has no row in February. `PemeriksaKewajiban.rencana` applies the same schedule rules up to the end of the period shown and returns the dates that have no occurrence yet. They are drawn with a dashed border and lead to the obligation.

**Documents with several signers.** Tawqi holds each signer's progress (ACT-74), and the home page does not call Tawqi for every document on every visit. Such a document stays in a signer's list until the last one has signed; the line says so.

**Cost.** The page runs one query per source and per open audit or accreditation round. Evidence states of open rounds are computed as on the round's page.

Layout: the list stands beside the calendar from 90rem, above it on narrower screens. Colours repeat what the text says: the state of an obligation is also in the line's text for screen readers.
