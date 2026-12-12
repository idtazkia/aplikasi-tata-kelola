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

## R6. History from the founding, with missing documents

> If we migrate from the foundation (several years back, not much of a data anyway), how do we handle missing docs? By which I mean missing because we're not producing it, mostly due to lack of knowledge, some due to negligence, some due to lack of clear responsibility. On one hand, I'd like to preserve history. On the other hand, this can be unnecessary hassle if assessors see it.

**Response.** "Missing documents" mixes two things: the fact (who held which position from when) and the evidence (the decree that should have appointed them). The fact is usually knowable without the decree: from payroll, PDDikti reports, minutes, letters the holder signed, and people's memory. So the history is recorded, and each fact states how it is supported: a decree, other evidence, or undocumented. Approximate dates are marked as such rather than invented to the day.

Two lines are drawn. First, no document is created afterwards and dated in the past: that is forgery (KUHP Pasal 263), and far worse in front of an assessor than a gap. Where a formal basis is needed now (a current official never given a decree), a confirming decree is issued, dated on its issue date, confirming the appointment from its actual start. Second, the gaps are not hidden: the application lists facts without a decree, and the quality unit records the list as a finding with corrective action.

On assessors: they do not browse this application; they see the evidence staged for each accreditation item, and the assessment window covers recent years, not the founding. Within the window, a documented gap with its corrective action shows the quality cycle working (find, fix, prevent); for an institution in its first accreditation cycle, a flawless record is less credible than a record of improvement.

**Changed.** ORG-11a (basis of every fact, no default), ORG-11b (approximate dates), ORG-20a (facts without a decree as of a date). Q7 decided.

**Lesson.** Missing records are a data-quality status to record, not something to hide or to fill in after the fact. The model gets one more attribute (basis), and the institution gets a list it can act on.

## R7. Formal approval

> Q8 : let's make it formal process. Add formal approval workflow

**Response.** The draft proposed that the administrator enacts a change set by citing the signed decree, keeping officials out of the application. The reviewer chose a formal approval workflow inside the application instead. The statute already prescribes the route: the Foundation sets the structure and its personnel on the Ketua's proposal (Pasal 7), and the Senate gives consideration on appointments (Pasal 9, 17, 22). The route is stored as data per kind of change, so a rename skips the Senate while an appointment does not.

Each step is performed by whoever holds the named position on that date, including a Pelaksana Harian standing in for an absent Ketua (Pasal 10). The approval mechanism thus reads the very data this module maintains: positions and holders over time.

**Changed.** ORG-25a to ORG-25f (states, route as data, approver resolved from positions, step record, no editing after submission, notifications). ADR-0005 rule 3 now includes approval. Q8 decided; Q9 added (how the Foundation, an external body, acts in the route).

**New question.** The answer raised a question that did not exist before: the route ends with the Foundation, which is outside the institution and has no place in the application. How does it act? Recorded as Q9. This is normal in a requirements phase: each decision narrows the design and exposes the next question, so the list of open questions does not shrink steadily. Expect it to grow before it converges, and record each new question with the decision that raised it, so the reason for it is not lost.

**Lesson.** The analyst's proposal kept the application simple; the product owner chose control over simplicity. Both are legitimate; the requirement records which was chosen and why. A second effect: approval needs user identity, so part of this module is built only after the Access module, and the build order says so.

## R8. Integration deferred to its own phase

> Q6 : defer. We'll allocate dedicated phase for integration later. In that phase, we will define API structure not only for silincah, but also for tawqi and other apps.

**Response.** Agreed. Built inside each module, every connection would set its own conventions (naming, identifiers, authentication between applications, errors), and the other applications would meet several styles from one system. A single phase designs them together.

The decision moves more than this module's question. The analyst's first reading moved Tawqi out of the Decrees module and SILINCAH's number requests out of the Register module, both into the integration phase; see the correction below.

**Correction by the reviewer.** The analyst read "integration" as every connection and moved Tawqi out of the Decrees module. The reviewer corrected it:

> Tawqi's API should be freezed by now, therefore we can use it in Module 4. It's GOV's public facing API endpoint that I'd like to defer, not the API client

Two directions were confused. As a *client*, this application calls an API whose contract belongs to someone else; Tawqi's is published and stable, so the work can start now; a change to it is requested from Tawqi, not designed here. As a *provider*, this application offers an API whose contract it must design, and other systems will depend on that design for years; that is what benefits from one deliberate phase.

**Changed.** Q6 decided. Build order: new "Integration phase" section separating client from provider; Decrees calls Tawqi in Module 4; the provider API phase precedes the governance core release. Context: SILINCAH's connection points to the integration phase. Q10 added: reading Tawqi's API showed that it keeps its own positions and holders, the same facts this module records.

**Lesson.** A deferral is a decision too. It has to say exactly what is deferred, where the work goes, and what it constrains. "Defer integration" was ambiguous; the reviewer had to correct the analyst's reading, and the correction is worth keeping: *who owns the contract* decides whether integration work can start now or needs design first.

## R9. Unclear questions; single seats; warnings instead of refusals

> Q1 and Q2 look related. Please explain what you are asking. Is it when to implement, or the business rules?

**Response.** Both are business rules, and they ask different things. The draft wrote them in the analyst's shorthand ("multi-seat positions", "refused or reported") without the concrete cases behind them, so the reviewer could not tell what was being decided. Rewritten with cases:

- Q1: the rule "one holder at a time" fits a Ketua, but not the Senate's lecturer representatives (several at once, with terms) or a committee created by a decree. Model them as positions with several seats, or as memberships of a body?
- Q2: the Foundation reappoints someone for a third consecutive term, which the statute forbids. Does the application block the record (and the record no longer reflects what happened), or accept it with a warning?

The analyst added a distinction behind Q2: *integrity rules* keep the data coherent (no two Ketua at once, no unit its own ancestor) and must be refused; *policy rules* come from the statute and can be broken in reality (term and age limits) and are better reported.

> Q2 : report/display warning. Q1 : ok, let's do single seat only for now. I need to see and simulate how things go before designing the structure.

**Changed.** ORG-09 (one seat per position), ORG-12 simplified, ORG-15 (warning, with acceptance case), multi-seat positions and bodies listed as out of scope. Q1 and Q2 decided. Whether the integrity/policy distinction becomes a rule for every module is not decided.

**Lesson.** A question to a reviewer is a requirement artefact too: it needs the concrete case, the options, and the consequence of each, in the reviewer's terms. Second lesson: "I need to see it working before designing it" is a legitimate answer. Building the simple case first and deferring the hard one is cheaper than designing the hard one from imagination; the requirement records the deferral so it is not forgotten.

## R10. Reporting line: a second relation

> Q3 : please explain

**Response.** The unit tree records what sits inside what; the reporting line records who answers to whom. In the SOTK they differ: the study programs, the finance section, and the quality section all sit directly under the institution, yet their heads report to the first deputy, the second deputy, and the Ketua respectively. The SOTK's org chart draws reporting lines, not the unit tree. And the first problem this document opens with (cooperation moving between the deputies' portfolios) is a change of reporting line.

Three options were offered: record reporting lines now as a second relation with history; fold them into the unit tree by adding units such as a "Bidang Akademik" that the SOTK does not have; or defer until a function needs them. The second makes the tree disagree with the legal structure; the third loses the history of the portfolio change.

> Ok, go with A

**Changed.** ORG-08 (reporting line between positions, with history, changed through change sets, no cycles), ORG-08a (org chart drawn from it; no other function depends on it yet). Change items include changing a reporting line. Q3 decided.

**Lesson.** Two relations that look alike (contained in, reports to) are often merged in a first model because the org chart seems to show one tree. Checking the model against a real case (SOTK Pasal 7) shows they diverge. Keeping both costs one more table; merging them would make one of the two questions unanswerable.

## R11. The Foundation in the tree

> Explain the consequences of options for Q5

**Response.** Three options, compared by their effect on requirements already decided rather than on the tree alone: (1) the Foundation outside, named only on decrees; (2) one Foundation unit at the root, holding only the positions that act on the institution; (3) the Foundation's whole structure.

Option 1 leaves the Ketua's reporting line (Q3) and the last approval step (Q8) pointing at nothing, each needing an exception, and the Foundation's signatory becomes free text that drifts between decrees. Option 3 records a structure the institution does not own and learns about late. Option 2 matches the SOTK, which lists the Foundation first in the structure (Pasal 6), and makes the Foundation step an ordinary step on a position. It brings one new requirement: the institution cannot approve the Foundation's own appointments, only record them, so those facts need a record-only route.

The analyst's first proposal had been option 1; the comparison against later decisions changed it to option 2.

> Yes option 2. Option 1 will lead to dangling record. Option 3 is too invasive, we might need to create app user for Yayasan, and their PICs are not known to be responsive.

**Changed.** ORG-02 (governing body at the root), ORG-02a (Foundation unit, positions that act on the institution only), ORG-25g (record-only route). Q5 decided; the same reasons (no accounts for the Foundation, unresponsive contacts) decided Q9: the administrator records the Foundation's signed decree as its decision step.

**Lesson.** An early proposal can be right when made and wrong later: Q5 was proposed before Q3 and Q8 were decided, and those decisions changed the answer. Open questions should be re-checked against each new decision, not answered in the order they were listed. The reviewer's reasons add what the document could not know: how responsive the people behind an option are, which decides whether a design that depends on them will work.

## R12. Two applications recording position holders

> explain Q10

**Response.** Reading Tawqi's manual showed that the two applications do not record the same fact. Both start from the same appointment decree, but this module records *X holds position P in the organization* (every position, with statuses such as Pelaksana Harian and full history), while Tawqi records *X is authorized to sign as P* (signing positions only; the holding issues a certificate and an activation). The question "which one is the source" therefore dissolves: each is the source of its own fact, and the risk is that they diverge.

The cases were ranked by harm. A new holder entered here but not in Tawqi fails loudly (Tawqi refuses the document). An official dismissed early, ended here but not in Tawqi, can still sign until the term's end in Tawqi: the dangerous case.

Today's Tawqi API allows reading today's holders with an application key; writing goes through an admin API meant for a person (short-lived token, no ending of holdings). The analyst called Tawqi's contract frozen and proposed leaving automatic push out.

> Correction : not 100% frozen as written on stone. I control all apps (tawqi, silincah, and this). Maybe soften 'frozen' into 'stable'. We can raise feature or change request to tawqi no problem. Separate session in tawqi will assess the impact to other connected apps.

**Changed.** ORG-07c (Tawqi position code on signing positions). Q10 decided: reconciliation in Module 4; automatic push becomes a change request to Tawqi, assessed there for its impact on Tawqi's other clients.

**Lesson.** Two systems that seem to hold the same data often hold two facts with a common origin; naming the facts precisely turns a conflict about ownership into a question of keeping them in agreement. And "stable" is not "frozen": an interface owned by the same team can change, but the change is requested from its owner and weighed against every application that uses it, not made by the first application that wants it.

## R13. This application as the only source of signer assignments

> In fact, once this app go-live, we can even lock tawqi's signer management UI so the assignments come 100% from this app.

**Response.** This removes double entry, and with it most of the divergence ranked in R12. Checking the idea against Tawqi's current behaviour gives the content of a change request to Tawqi, to be assessed in a Tawqi session for its impact on Tawqi's other clients:

1. An application credential that can appoint, end a holding early, and correct identifiers, idempotently and with the decree file. Today's admin API takes a personal, short-lived token and cannot end a holding.
2. Acting holders. Tawqi refuses overlapping terms on one position, but a Pelaksana Harian overlaps the definitive holder (ORG-12) and the statute has the PH Ketua sign in the Ketua's absence (Statuta Pasal 10). Tawqi needs an acting status on a holding, or a separate position per acting role.
3. The lock as a setting per installation: the university uses its own Tawqi installation without this application.
4. An emergency path for Tawqi's admin while this application is down, logged and reconciled here afterwards.

Activation stays in Tawqi: the official's consent, authenticator, and key never pass through this application.

It also exposes a gap here: Tawqi requires the holder's NIP, and ORG-10 stores none (employment data was left to HR). Recorded as Q11.

**Changed.** Q10's decision extended with the target state; Q11 added.

**Follow-up (12 Dec 2026).** Tawqi has since built idempotent appointment, early end, and identifier correction in its admin API, still with a personal token of at most 24 hours. Pushing holders uses that API; configuration goes in Tawqi's provisioning file. Design: [Module 4, tawqi-integration.md](../04-decrees/tawqi-integration.md). Items 1 (application credential) to 4 remain open in Tawqi. Later the same day Tawqi released all four (2026.12.12), and the product owner decided that a Plh is sent too.

**Lesson.** A late remark ("we can even lock the other UI") can be the most consequential one: it turns two systems that need reconciling into one source and one consumer. Following it through against the real behaviour of the other system produces concrete work for its owner, and a gap in this module's own data.

## R14. Acting holders are policy; a minimal employee record

> Actually, acting holders is something we need to decide here, since it's more of organizational policy than technical signing process. About the NIP, we plan to implement HR after ORG. Therefore, this app needs to have minimalistic employee record so it can function properly. I think full name with title, office email, mobile phone, NIP, and NIDN (not-mandatory) is sufficient. Job assignment and membership are managed in this app. Payroll, attendance, etc, we don't need here

**Response.** R13 had listed acting holders among the changes to request from Tawqi. The reviewer moved it: who may act for whom, with what authority, and how it shows on a document is the institution's policy, decided in this module; Tawqi only has to represent the result. The policy questions are listed separately (Q13).

On the employee record: the institution's architecture notes already decide that this application holds a minimal employee master until the institution joins the HR application, which then owns it. The reviewer fixed its fields. Excluded: payroll, attendance, leave.

**Changed.** ORG-10 (minimal employee record, with required and optional fields; ownership moves to the HR application when joined). Q11 decided. Q12 added: the chair of the Foundation holds a position but is not an employee.

**Lesson.** A detail raised by a neighbouring system (Tawqi needs an NIP; Tawqi refuses overlapping terms) is often a question of this system's domain in disguise. Answering it in the neighbour would put organizational policy into a signing service.

## R15. Who needs an NIP

> Is Ketua Yayasan relevant here? Yayasan is a 'record only' entity. Its personnel don't do signing with Tawqi, while we need NIP only for writing the signature block, right?

**Response.** The chair of the Foundation stays in the record: the Foundation's approval step, the top of the Ketua's reporting line, and the signatory of appointment decrees all point to that position. The NIP, though, serves only employees: Tawqi requires it on every appointment (`nidn` may be null, `nip` may not), the signature block prints what Tawqi returns, and it is the likely key for matching people when the institution joins the HR application. The Foundation's personnel are neither employees nor signers.

So the question shrinks: allow a person who is not an employee, and forbid such a person a signing position, which guarantees that Tawqi always receives an NIP.

> Yes, Tawqi signer can only be employee, therefore NIP is a must-have.

**Changed.** ORG-10a (non-employee persons), ORG-10b (only employees hold positions with a Tawqi code). Q12 decided.

**Lesson.** The reviewer questioned whether the case behind Q12 mattered at all. Answering it meant listing what the field is actually used for; once the uses were listed, a required-field problem became a rule about who may hold which position, which is easier to enforce and to explain.

## R16. A provisional policy for acting holders

The analyst listed six questions on acting holders, each with a proposal, noting that the statute covers only the Ketua (Pasal 10) and that the government's rules for acting officials (UU 30/2014 Pasal 14) are a familiar model but do not bind a private institution: two kinds (Plt fills a vacancy, Plh covers an absence); the Ketua's Plh follows from the statute once the absence is recorded, other Plh are designated by the superior; a Plt by decree of whoever appoints the definitive holder; authority limited per document type; "Plh." or "Plt." before the title; a Plh at most about 30 days.

> Your proposal makes sense. I currently don't have better option and I don't think Yayasan has a written rule on this either. Go with it for now, we can do change request later when necessary.

**Changed.** ORG-12a to ORG-12f, with a note that the policy is provisional. Q13 decided. Tawqi's change request (R13, item 2) now only has to represent what this module decides: overlapping acting holdings and the prefixed title.

**Lesson.** Software often meets a rule the institution never wrote down. The application cannot wait for it, and must not hide the choice in code either. The requirement says the policy is provisional and why, the values that may change are data with effective dates, and the path to change them is named. Two side effects: the reporting line decided in R10 found its first use (who designates a Plh), and the warning-not-refusal stance of R9 applied again (an overlong Plh).

## R17. A route for imported history

Raised by the analyst while planning the import of history (Q7). Every change goes through a change set, and a change set is approved before it takes effect (ORG-25a). Imported history would then ask today's Ketua and Foundation to approve a 2019 appointment, and record an approval trail that never happened. The record-only route (ORG-25g, for the Foundation's own facts) skips approval; the question was whether imported history uses it, or a route of its own that reports can tell apart.

> Explain your question again, I don't comprehend

The question was restated with an example: an appointment in 2019 with a decree, a rename in 2021 without one, and what the approval steps would claim if they ran today.

> Ok, go separate route.

**Changed.** ORG-25h (import route); Q14 recorded as decided. Schema: the route's allowed values extended by a new migration, not by editing the pushed one.

**Lesson.** A question the reviewer cannot follow is the analyst's failure, not the reviewer's: it was stated in terms of the design (routes, approval steps) instead of the case it is about. Restated with a concrete example, it was decided in one line. Second lesson, in the schema: a migration that has been pushed is never edited, because databases that already ran it would refuse the changed version; the change is a new migration.
