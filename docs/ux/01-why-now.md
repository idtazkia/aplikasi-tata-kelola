# 1. Why the interface is analysed after the features

## The usual order

User analysis belongs to the requirements phase: stakeholders, their roles, the features each role needs, the screens, then mockups tried with users, and only then code. A mockup is redrawn in an hour; a built page with its tests, manual chapter, and screenshots takes far longer. For most applications the users' work is also the main source of requirements, so skipping them means guessing what to build.

## What was different here

The requirements did not come from users. They came from documents: the statute, the organization and work procedure (SOTK), the quality assurance books, decrees and their numbering archive, accreditation instruments, and the regulations behind them. Those documents already fix what must be recorded, who decides, in which order, and what counts as evidence. A user interview does not change whether a Plt may sign a decree.

That made the order of risk unusual:

| Question | If answered wrongly | Where the answer was |
|---|---|---|
| What are the facts, and how do they change over time? | Data model and every module on top of it are redone | Documents |
| Which rules must hold, and who decides? | The record cannot be trusted as evidence | Documents |
| Can the parts work together: decree, number, signature, evidence, audit, accreditation? | Modules are redesigned | Only by building them |
| How does each person reach their work? | Pages, menu, and manual are redone | Users |

The first three were answered first, because the fourth depends on them and a mistake in them costs more. The pages were built as plain forms and lists on one shared layout, enough to use and test every rule.

Two more conditions made it affordable:

- **Nothing is deployed.** No user has learned the current menu and no training has been held, so moving a page costs only the change itself.
- **Pages are thin.** Rules live in the services and the database. A page can be split, merged, or moved without touching a rule, and the scenario tests, which call the services, stay valid. The browser tests, the manual, and its screenshots do change.

## What it cost

The order was not free. These are its effects on the pages as they stand:

1. The menu follows the modules, because each module added its own group. Every employee sees 36 menu entries; someone holding both administrator roles sees 55.
2. One person's work is spread over modules: the home page, *Tugas persetujuan*, *Kewajiban saya*, and *Tindak lanjut* each list things to do.
3. Names come from the design, not from the reader: *Fakta tanpa SK*, *Token API*, *Temuan* beside *Temuan audit*.
4. Some pages hold everything a module can do to one record. The decree draft and the plan version have 17 forms each.
5. Only the home page was laid out for a phone, although reviewing and approving are the tasks most likely done on one.
6. Access was checked rule by rule, never as a whole. Drawing the matrix in step 5 exposed a page that showed more than its requirement allowed ([matrix, section 4](05-role-screen-matrix.md#4-defects-found-while-drawing-the-matrix)).

A stakeholder list existed from the start (`docs/01-vision-and-scope.md`) and every module named its actors. What was missing is the view across modules: one person, all their roles, all their screens. Writing that down after Module 2, when roles were decided, would have prevented 1, 2, and 6 at little cost.

## When not to copy this order

Analyse users first when any of these holds:

- the requirements come from how people work, not from written rules;
- the users are the public or customers, who can leave;
- an existing application is being replaced, and its users already have habits;
- pages and rules share the same code;
- the users are many, or the release date is fixed, so that a wrong page cannot be withdrawn.

## The deadline for this step

It must be finished before the first release to users (`docs/05-build-order.md`). After that, every moved page costs retraining.

## What is open and what is fixed

| Open | Fixed by the modules |
|---|---|
| Menu, names on screen, grouping, order | Facts stored and their history |
| Splitting or merging pages, steps within a form | Who may decide, sign, or read |
| What a role sees first | Numbering, approval routes, evidence rules |
| Layout on a phone | Plain stylesheet, HTMX and Alpine, no front-end build (ADR-0006) |

If a user's need contradicts a fixed item, it goes back to that module's requirements as a review entry. It is not worked around on the page.
