# Module 12: Home page — requirements

Requested by the product owner, 12 Dec 2026:

> the institution calendar should be the home/dashboard page, shown in full after login, with todo items in prominent display sorted by urgency

The module stores nothing. It shows what the other modules already record.

## To-do list

- **HOM-10** After signing in, an employee sees what they have to do, from every module:

| Module | To do | Date |
|---|---|---|
| Organization | An approval step of a change set | none |
| Decrees, Activities, Integration | A document waiting for the person's signature in Tawqi | none |
| Activities | Evidence missing on an activity the person is responsible for | the activity's deadline for completeness |
| Activities | A follow-up of a position the person exercises | its deadline |
| Study programs | An accreditation that ends, for the unit's head and quality assurance | last day |
| Obligations | An occurrence the person owns that is not met | due date |
| Quality | An audit plan to approve; a checklist to answer; an audit to complete; a finding to answer, to decide, to plan for, to verify | visit date or deadline where one exists |
| Accreditation | Evidence returned to a program; evidence to judge | none |

- **HOM-11** An administrator of organization data also sees: decrees the signer returned, decrees Tawqi did not receive, decrees near their end, numbers reserved too long, requests of other applications that need a decision, failed callbacks.
- **HOM-12** Most urgent first: overdue (oldest first), due today, waiting without a date, due later (nearest first). Work without a date stands before later work because another person is waiting for it.
- **HOM-13** Dated work appears a set number of days ahead (`tatakelola.beranda.hari-tugas`). An accreditation that ends appears as early as its first reminder (PRG-32).
- **HOM-14** Each line states what to do, why, the date and the days left, and leads to the page where it is done. The list holds only what the person may do.

## Calendar

- **HOM-20** Below or beside the list, the calendar of the whole institution in full: obligations with their state, obligations planned for later in the period (OBL-24), activities, dates of the academic calendar, accreditation stages and ends, holidays. Every employee sees the same calendar.
- **HOM-21** A month as a grid of weeks from Monday, today marked; previous and next month. A year as twelve lists, for the annual plan.
- **HOM-22** Filters by unit and by kind. Entries for the whole institution and for the units above stay when a unit is chosen.
- **HOM-23** The same obligation of several units on the same day is one line with the number of units and the state that needs attention most.
- **HOM-24** An activity registered for an obligation is shown once, as the obligation. An activity of more than a week is shown on its first and last day.
- **HOM-25** On a phone the grid becomes a list of the days that have something.

## Not included

- Entering a date directly in the calendar. A recurring duty is an obligation (Module 7), a single event is an activity (Module 5), a semester date comes from the academic calendar; each has a source and an owner.
- Export to another calendar application.
