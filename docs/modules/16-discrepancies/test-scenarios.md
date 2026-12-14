# Module 16: Discrepancies — test scenarios

| Id | Requirement | Scenario | Expected |
|---|---|---|---|
| TM-01 | DQ-01 | Import the example history and the example register | Duplicate number, missing copy, decree not loaded, change set without decree each listed once, with a link that opens |
| TM-02 | DQ-01, DQ-02 | An employee with the phone "BELUM DIISI"; then corrected | Listed, then gone |
| TM-03 | DQ-01, DQ-02 | A position loses its holder; then a holder is recorded | Listed, then gone |
| TM-04 | DQ-10, DQ-21 | Give a problem to an employee | Notification and home page line for the employee; the administrator's count drops by one |
| TM-05 | DQ-10 | Deadline in the past; no person; an outsider | Refused; nothing stored |
| TM-06 | DQ-11, DQ-12 | Close a duplicate number without a reason, then with one; open it again | Refused; off the list with reason, document, person; back on the list |
| TM-07 | DQ-11 | Close missing employee data | Refused |
| TM-08 | DQ-13 | The person responsible, and another employee, open and close the problem | The first may; the second gets 404 |
| TM-09 | DQ-14 | Write down a problem and close it | Listed under *Dicatat manual*, then closed |
| TM-10 | DQ-15 | After TM-04, TM-06, TM-09 | Each action in the audit trail with its name |
| TM-11 | DQ-02 | A problem given to someone, then the data is corrected | Off every list; its page says the data has changed |
| TM-20 | DQ-03, DQ-10, DQ-11 | Browser: filter by kind, open, assign, close, open again | As above, no errors on the page, usable at 390 px |
