# Module 1: Organization — requirements review

Record of the product owner's review of the requirements draft (commit "Module 1 requirements, draft"). Each entry keeps the challenge in the reviewer's words, the analyst's response, and what changed. The draft was written from documents; this review is where it met someone who knows how the institution actually works and where other systems have failed.

Read it alongside the history: each entry corresponds to the commits that follow the draft.

## R1. Personal data in a public repository

> Keep in mind that this is public repo. We need to sanitize PII.

**Response.** A scan of every file and commit message in the repository against the institution's staff records found no personal data; the draft names positions, never people. A convention alone relies on remembering it, so the maintainer's machine now runs commit hooks that refuse staff names, ID numbers, phone numbers, and real email addresses. The hooks and their name list stay outside the repository, since the list is itself personal data.

**Changed.** `CLAUDE.md` notes the hooks.

**Lesson.** A public repository is a publication. Git history keeps what was deleted, so the check has to run before the commit, not after.

## R2. Deletion, moving positions, and a stable historical record

> You haven't mentioned about deletion and position movement. We need a stable historical record, so we can go back in time and see: 1. What is the org structure at that time. 2. Who hold the position. 3. Signed/issued docs still can show the old dept name (if it's been renamed).

**Response.** The draft had renames and a tree for a past date, but nothing on how records end, how positions move, or what a document shows later. Underneath the three points is one distinction: a *change* (reality changed on a date; close the old record, open a new one) versus a *correction* (the record was wrong; fix it in place). Deletion follows: anything that was in effect ends instead of being deleted.

**Changed.** History section; ORG-05 to ORG-07b (name history, dissolution, merge and split, moving positions, abolition); ORG-16 extended; ORG-19 (names as of a date for other modules); ORG-20 (removal only for mistakes). Q4 decided.

**Lesson.** "Keep history" is not one requirement. It splits into questions a reviewer can test: what was the structure, who held what, what did the document say.

## R3. Is there a workflow, or just add, remove, rename?

> What about the UX. Does org structure change have dedicated feature/workflow? Or one just simply adding/removing/renaming depts? This is a major problem in Univ, albeit happens in curriculum editing. Academic or lecturer editing course name willy nilly, breaking graduated students' transcripts.

**Response.** A correct data model does not protect history if the page offers a plain "Edit" button: someone renames in place and the old name is gone. The protection has to be in the user interface. Structural changes go through a change set (draft, preview, consequence check, enact all at once on an effective date); a correction is a separate, deliberate action with a reason and an impact shown first. The institution's curriculum rules already draw the same line (erratum versus new course version).

**Changed.** ORG-21 to ORG-28; "as of" date and history timeline in ORG-06; Q8 added.

**Lesson.** Requirements are not only about data. A failure the reviewer has seen in another system (transcripts broken by editing course names) is the strongest source of requirements an analyst can get, and the fix for it was in the workflow, not the schema.

## R4. One module, or every module?

> Note my example above, this case also applicable to various aspects of the organization, not only org structure. Do we need to revisit this on each related module (curriculum, standar mutu, etc), or define globally to be referred later in detail for each module?

**Response.** Define the rule once, as an architecture decision, and let each module state only its specifics (which attributes keep history, its change items, what an erratum is, who enacts). Otherwise each module re-argues the principle and the arguments drift apart. The code is a different matter: build the mechanism concretely in this module and extract shared code when a second module needs it.

**Changed.** ADR-0005; the quality attribute "history is never rewritten" points to it; the module's history section keeps only a table of specifics.

**Lesson.** Reviewing one module can surface a decision that belongs to the whole system. A principle can be global from day one; shared code should wait for a second real case.

## R5. Record the review itself

> Did you record my questions/challenges? I think they need to be documented as well, for teaching purposes.

**Response.** They were reflected in the changes but not recorded as challenges; a reader of the final requirements would see the result without the reasoning that produced it. This file records them.

**Lesson.** The final document shows what was decided. The review record shows why, and which decisions came from the analyst's reading and which from the product owner's experience.
