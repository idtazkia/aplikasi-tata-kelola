# Module 12: Home page — test scenarios

IDs are prefixed `TB`. TB-01 to TB-15 start from the Module 7 starting point (obligations, academic calendar 2026/2027, holidays); TB-20 onward are checked inside the scenarios of the module that owns the record.

| ID | Scenario | Expected |
|---|---|---|
| TB-01 | Work overdue, due today, without a date, and due later | In that order; overdue oldest first, later nearest first |
| TB-02 | An occurrence due after the number of days ahead | Not listed until it is within them |
| TB-03 | An activity registered for an obligation, its evidence missing | One line |
| TB-04 | A person without any work | Says so |
| TB-10 | The month with the collection of RPS, two programs | One line, "2 unit"; with one unit chosen, that unit's line |
| TB-11 | One of the two programs met it | The line keeps the state of the other |
| TB-12 | The year | Twelve months; each entry in the month it starts |
| TB-13 | Holidays and academic dates with a unit chosen, and with a kind chosen | Stay with a unit; with a kind, holidays stay |
| TB-14 | An activity of ten days; one of three days | First and last day; every day |
| TB-15 | The activity of an obligation on its due date | Shown once, as the obligation |
| TB-16 | The year in January, before any occurrence exists | Audit on 30 June, review meeting 30 days after it, maintenance every three months, the survey chain from the academic calendar, all planned; nothing stored |
| TB-17 | A planned date whose occurrence is then created; the survey completed early | Shown once, as the occurrence; the survey report counts from the completion |
| TB-20 | Approval step; document waiting for a signature | In the list of the person who acts for the position, not of others |
| TB-21 | Decree returned; not received by Tawqi; near its end; number reserved too long | In the administrator's list only; a unit's returned draft in the list of its sender and the unit's head (TK-83) |
| TB-22 | Request of another application to check or held up; failed callback | In the administrator's list only |
| TB-23 | Accreditation within the longest reminder; ended | Unit's head and quality assurance; the administrator too once ended |
| TB-24 | Audit: plan submitted, approved, finding recorded, report final, closure submitted | Ketua; auditee's head and team; auditee's head; auditee's head with the RTL date; lead auditor |
| TB-25 | Evidence cited, returned | Quality assurance to judge; program's head to improve |
| TB-30 | Browser: sign in, see the list and the month, go to the next month, to the year, filter | As above, no errors on the page |
