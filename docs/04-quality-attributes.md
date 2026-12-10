# Quality attributes

Functional requirements say what the application does. Quality attributes say how well, and they decide most of the architecture. Each one below has a scenario that can be tested.

| Attribute | Scenario | Consequence for the design |
|---|---|---|
| History is never rewritten | A prodi is moved under a new faculty on 1 Jan 2028. A report on 2027 still shows it directly under the institution | Every fact carries a validity period; a change closes one period and opens another instead of updating in place; edits are classified as changes or corrections (ADR-0005) |
| Integrity under concurrency | Two staff allocate a decree number at the same moment | Both get different numbers, with no gap and no duplicate. Enforced by the database, not by application code alone |
| No conflicting facts | Someone enters a second head of a unit for an overlapping period | Refused when saved, with a message naming the conflict |
| Change of structure without migration | The institution becomes a university and adds a faculty level | Adding a unit type and its allowed parents is data entry, not a schema change |
| Low operating effort | One person maintains the installation part time | One application, one database, no message broker; backups are a database dump plus a file directory |
| Personal data protection | A person's data is requested or must be corrected (UU 27/2022) | Personal data sits in few tables with a known owner module; nothing personal is in the source repository |
| Traceability | An assessor asks how a strategic target was realized | A query follows links from target to indicator to activity to evidence; missing links are reported, not hidden |
| Replaceable neighbours | The academic system is rewritten | Integration through documented APIs only; no shared tables |

## Constraints

| Constraint | Source |
|---|---|
| Login through Google Workspace shared with another institution; the token carries the domain but not the organizational unit | Institution's identity setup |
| No Node.js or PHP for applications built in-house | Decision of the maintainer: supply-chain security of npm in 2024–2026; PHP lacks native background processing and scheduling |
| Every document the application issues is signed in Tawqi; there is no paper path | Institutional decision, 9 Dec 2026 |
| Source code is public; installation data and secrets are not | ADR-0002 |
