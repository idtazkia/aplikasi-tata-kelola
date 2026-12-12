# Module 4: Decrees — requirements review

Record of the product owner's review of the Decrees requirements, in the form of the earlier modules' reviews: the challenge in the reviewer's words, the analyst's response, and what changed.

## R1. A generic template here, the institution's letterhead in the deploy repository

Q1 proposed rendering with Typst from a decree template in this repository, with the letterhead's logo, name, and address loaded per installation.

> provide generic template with generic letterhead. The actual STMIK letterhead will be in the private deploy repo.

**Response.** This applies ADR-0002 to documents: the public repository holds code and invented data, the installation repository holds the institution's own material. The template here has a generic letterhead (an invented institution, placeholder logo), so tests, the manual, and anyone reusing the code render complete decrees. The installation supplies its letterhead as files the template reads, in the same place for every installation; the application fails at startup when the configured letterhead is missing, rather than issuing a decree with the generic one.

**Changed.** Q1 decided. DEC-17 added: rendering, generic letterhead, installation letterhead from configuration with no fallback.

**Lesson.** The analyst separated the letterhead's data (name, address, logo) from its layout; the reviewer drew the line one step further, at the letterhead as a whole. Layout is also part of an institution's identity (the STMIK letterhead puts the institution's name in the footer, not the header), so a generic layout with STMIK's data would still not be STMIK's letterhead.

## R2. Q2 to Q5 as proposed

> Q2: agree. Q3: yes. Q4: yes. Q5: yes.

**Changed.** Q2: a rejected decree's number is cancelled with the signer's reason, and the corrected draft takes a new number (DEC-14). Q3: the change set's route runs before submission, and the signature completes the last step when that step belongs to the issuing position (DEC-31). Q4: external decrees are recorded here with decisions (DEC-40). Q5: the archive is imported with scans, numbers, subjects, dates, relations, and full text where a JSON source exists, links to Module 1 facts confirmed one by one (DEC-41).

## R3. Every decree is issued; read access is set per decree

Q6 proposed that every employee reads every decree except one marked restricted, and that decrees issued here never print identifiers such as NIK.

> issue all decrees, even with PII. Read access is regulated per decree, not readable by all.

**Response.** Two corrections. First, the application does not decide what a decree may contain: a decree carries whatever the decision needs, an NIK included. Second, the proposal had the default the wrong way round. "Readable by all unless restricted" leaks a decree whose author forgot to restrict it; "readable by those it is given to" fails safe. With no default (the installation's policy), the readers are chosen for each decree when it is submitted: all employees, the holders of named positions, the members of named units, or named persons.

The analyst adds one rule the answer did not state, flagged for the reviewer: the signer and the persons a decree names always read it. A person appointed, assigned, or sanctioned by a decree needs it to act on it, and UU PDP 27/2022 gives them access to their own data. If the reviewer disagrees, DEC-50 changes in that clause only.

**Changed.** Q6 decided. DEC-50 rewritten: readers chosen per decree when submitted, with no default; signer and named persons always included; the administrator reads every decree, since they draft and import them. DEC-53 added: the readers of a decree can be widened after it is set, and each widening is recorded; they are never narrowed, since a decree once read cannot be unread. The list of decrees and every search show only decrees the user may read, including their existence: a title can itself be personal data.

**Lesson.** Access rules for documents are about defaults more than about lists. The analyst wrote an exception list ("except restricted") and missed that the exception would be forgotten; deciding per document, with no default, makes the decision visible every time it is made.

## R4. Design choices A1 to A4

The design draft marked four choices the requirements left open.

> A1: Plt can sign all. A2: ok. A3: ok. A4: ok

**Response.** A1 proposed keeping ORG-12d's policy as written in Module 1: a Plt does not sign decrees on structure, appointments, or budget, with a required budget flag on every draft. The reviewer drops the restriction for a Plt. A Plt fills a vacancy (ORG-12) and holds the position until the definitive holder is appointed; a vacancy in the Ketua's office that lasts months cannot also stop every appointment and structural decree for those months. A Plh, who stands in for a present holder during a short absence, still signs no decree, and decrees wait for the holder's return.

**Changed.** DEC-12 restated; design A1 reduced to one rule (Plh refused, Plt allowed) and the budget flag removed. ORG-12d in Module 1 notes the revision for decrees. A2 (the signer's rejection returns the change set), A3 (decisions belong to the decree as a whole), and A4 (a change set carried by a decree waits for the signature, with the `keputusan_id` link and the `disetujui` status in Module 1) stand. The design is decided.

**Lesson.** The analyst carried a policy over from an earlier module's requirement without checking it against the case it constrains. ORG-12d was written when no module issued documents; applied to decrees, the Plt restriction would block the work a Plt is appointed to do. A rule copied forward is a proposal again in its new context.

## R5. Units draft, and a review comes before the signer

Asked whether the application can draft and approve decrees, the analyst found that a decree with a change set passes an approval route, while one without, such as a decree that puts an SOP into force, went from the administrator straight to the signer, and that only the administrator could draft. The proposal: the unit drafts, named reviewers approve or return with comments, the Senate's consideration is recorded where needed, then the signer.

> Yes, both, start with the review step

**Response.** DEC-60 to DEC-68. The analyst settled these points, which the answer did not cover; the product owner may change any of them:

- Reviewers are chosen per decree. Nothing in the application says which subject needs whom.
- Reviews run in parallel; the Senate considers after them.
- The sender reviews nothing. With few officials holding several positions, the same person may head the drafting unit and the reviewing position; someone else must then review.
- A new round asks every reviewer again, also after a small correction.
- The administrator may skip the review of a draft of no unit with a reason. Drafts sent by other applications are of this kind.

**Lesson.** The approval route was designed for changes to data, and the module took for granted that a decree carries one. Many decrees change no data here; for those the only check was the signature.
