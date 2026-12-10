# Module 3: Register — requirements review

Record of the product owner's review of the Register requirements, in the form of the earlier modules' reviews: the challenge in the reviewer's words, the analyst's response, and what changed.

## R1. No hand-kept register for January

Q1 proposed building the hand-kept register in the document repository before 1 January 2027 (JSON per register plus an allocation script), because this application has no production deployment planned by then.

> Still 20 days away, and if you observe this repo activity, we're not that busy that we issue SK everyday. Plenty of time for the development to catch up

**Response.** The repository's history supports this. The archive holds 62 decrees over three years (`registri/arsip-sk-lama.json`), about one every two to three weeks, so the first weeks of 2027 will see a handful of numbered documents. A separate allocation tool would be built, used for a few weeks, and then retired, while the risk it covers is small at this volume.

**Changed.** Q1 is decided: no hand-kept register tool. This application becomes the register from the first deployment that includes this module. A document set before then is numbered in sequence by hand and written down at once in a list with the fields of REG-12, which the application imports (REG-51) so the sequence continues without a gap or duplicate. The build order notes that this module brings the first production deployment forward: it is the first module whose users cannot wait for the governance core release.

**Lesson.** A deadline in the build order was stated as a date, but its weight depends on volume: how many documents fall due before the system exists. The analyst proposed a bridge from the date alone; the reviewer answered with the volume. Ask "how many, how often" before building a stopgap.

## R2. Every register runs in this application

Q4 proposed keeping `SK-KET` here and giving `ST` and student `S` letters to SILINCAH, after the decision of 8 Dec 2026 that SILINCAH manages `MEMO-*`.

> All registers run in this app. Either silincah asks for number, or it just send the content via API and get signed end result. I lean to the second option, therefore letterhead change won't ripple to each app.

**Response.** This supersedes the 8 Dec decision: one register for the institution, as the architecture notes already argue for HRIS (§10 H1, "content in, signed PDF out"). The second option moves more than numbering. The issuing application sends the content; this application composes the document with the institution's letterhead, allocates the number, sends it to Tawqi, and returns the number and the signed PDF. Letterhead, number format, and signer then change in one place. It also means this application renders documents for other applications, which the Decrees module needs anyway for its own decrees.

What is decided now is the ownership: every register is managed here. The interface (number only, or content in and signed document out) is the product owner's leaning toward the second, settled in the integration phase, where the API is designed.

The transition needs one rule. SILINCAH numbers memos in production today, and the API that would let it ask this application comes only with the integration phase. Two systems allocating in the same register at the same time is how duplicates come back, so until SILINCAH calls this application, the registers SILINCAH numbers today stay with SILINCAH and are recorded here (design A1). Each register has one manager at any moment; the manager of those registers changes once, when SILINCAH switches to the API. `SK-KET` for the academic calendar is allocated here from 1 Jan 2027: the clerk gives SILINCAH's academic staff the number, since `SK-KET` is shared with every other decree of the Ketua and cannot have two managers.

**Changed.** REG-05 states the end state and the transition; Q4 is decided; design A1 lists the transitional rows. In the document repository, PENOMORAN-NASKAH §2.2 and the architecture notes record the change of the 8 Dec decision.

**Lesson.** A question about ownership was answered with a different interface. Asking "who keeps the counter" put the boundary at the number; the reviewer moved it to the finished document, because what changes over time (letterhead, format, signer) sits on the document, not on the counter. When an answer widens a question, record both parts and their status separately: the ownership is decided, the interface is a leaning with a named moment to settle it.

## R3. No clerks per department; sequences stay per issuer

Q2 proposed a register clerk role granted per issuer code, so each office allocates its own numbers.

> decentralized register makes sense for manual human based allocation. It enables each dept to issue things quickly without waiting for rectorate just to get the number. But with an application that is specialized for maintaining corporate records, decentralization will only lead to fragmentation, duplication, and distribution of unnecessary tasks

**Response.** The proposal carried the manual practice into the application. A clerk per office exists because a paper register sits in one office and others would queue for it; an application serves concurrent requests at once, so the reason is gone and only the cost stays: a role to grant and revoke per office, people to train, numbering spread over desks that also keep their own lists. In the application, a number is a step of issuing a document, not a task of its own. Once the Decrees module issues decrees and other applications send documents through the integration phase's API, the number is allocated by the application when the document is set, with no one allocating it. Until then, the one manual path is the administrator of organization data, in one place.

The same argument was put to the per-issuer sequences of PENOMORAN-NASKAH §2.1, which were justified the same way ("without waiting for each other"). The product owner kept them (decision through the question form, 10 Dec 2026). They still carry information after the concurrency reason is gone: the issuer segment and its own count show who signed and how many the issuer issued this year, and the adopted rule stays as it is three weeks before it takes effect.

**Changed.** Q2 is decided: no register clerk role, no scoped roles; allocation, cancellation, recording, and attaching files are done by the administrator of organization data, and later by the application itself. Actors, REG-22, and design sections 3, 6, 7, and pages follow. Q3 (no confirmation per number) is moot as phrased and is marked so.

**Lesson.** A requirement copied from a manual process can carry a workaround for a limit the new system does not have. Ask what the practice protects against before modelling it. Here the same question had two answers: the clerk role protected only against queueing, so it went; the per-issuer sequence also carried information, so it stayed.

## R4. Q5 and Q6 accepted as proposed

> Q5 and Q6, go as you suggest

**Changed.** Q5: documents other than decrees carry a reference to another number (an erratum to its original); amend and revoke relations belong to decrees, in the Decrees module. Q6: the incoming-document agenda and the controlled document codes are built in this module. The requirements are marked reviewed.
