# Module 2: Access — requirements review

Record of the product owner's review of the Access requirements. Each entry keeps the challenge in the reviewer's words, the analyst's response, and what changed, as in Module 1 (`docs/modules/01-organization/review.md`).

## R1. Assessors do not sign in (raised while the draft was being written)

This entry is out of the usual order: the requirement arrived before the draft was finished, not in a review of a finished draft.

While preparing the draft, the analyst listed the questions the module would have to settle, among them: "Assessors: a read-only role for people outside the Google Workspace." Two accepted project documents assumed the same: the context diagram (`docs/02-context.md`) drew assessors reading this application ("read-only trace"), and the build order (`docs/05-build-order.md`) said Accreditation needs "Access for the assessors' read-only role". The analyst also noted that a Google consent screen restricted to the institution's domain would keep assessors out, and planned to ask how they would sign in.

> We don't need the assessors to have login, right? Either we generate public page like akreditasi.stmik.tazkia.ac.id, or we build something like Cloudflare's email OTP authentication

**Response.** Agreed, and it was already half-decided elsewhere. Module 1's review (R6) said assessors "do not browse this application; they see the evidence staged for each accreditation item". The institution already publishes accreditation evidence as a static site with a permanent address per document; its restricted documents sit in one folder behind a single Cloudflare Access rule, and Cloudflare Access offers the email one-time PIN the reviewer mentions. Assessors therefore get what the Accreditation module (9) exports, published on that site, openly or behind Cloudflare Access; this application keeps no assessor accounts, sessions, or personal data. With the Foundation's personnel already outside (Module 1, R11), every account in this application belongs to an employee, which is what lets ACC-02 admit a sign-in only for an employee recorded in Organization.

**Changed.** The draft was written without assessor accounts: the actors table and "Out of scope" name the exports. In the project documents, the context diagram now shows assessors reading the published accreditation site, fed by this application's exports, and the build order no longer gives Accreditation a dependency on an assessor role.

**Lesson.** A requirement can arrive in the middle of the work, and the cheapest moment to take it is before the draft is reviewed. It is still a change to accepted documents, and the record must say so: the context diagram and the build order said otherwise, and silently rewriting them would leave a reader unable to tell when and why the decision changed. Second, a requirement that changes who the users are reaches further than the module being written: search every document for the old assumption (here, the word "assessor") instead of fixing only the one in hand. The search also found that Module 1's review had already reached the same conclusion; the project-level documents had not been updated then, which is the inconsistency this entry closes.
