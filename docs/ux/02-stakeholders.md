# 2. Stakeholders

Extends the list in `docs/01-vision-and-scope.md`, which named interests only. A stakeholder is anyone who uses the application, supplies it, receives its output, or sets rules for it. Only the first group gets screens.

## People who use the screens

Frequency and device are assumptions (marked *a*) until confirmed with a person of that group.

| Stakeholder | What they come to do | How often (*a*) | Device (*a*) |
|---|---|---|---|
| Lecturer or staff member without a position | Find their own decrees, a valid SOP, who holds a position, what the institution has planned | A few times a semester | Phone, laptop |
| Administrative staff of a unit, as recorder | Register activities, attach evidence, write minutes and reports, draft decrees | Weekly | Desktop |
| Head of a supporting unit | Know what is due, close follow-ups, prepare the unit's yearly plan, answer an audit | Weekly; daily around an audit | Laptop, phone |
| Head of a study program (Koordinator Program Studi) | The same, and answer the program's accreditation items | Weekly; daily before a submission | Laptop |
| Wakil Ketua | Review decrees, approve, watch the units in their field | Weekly | Phone, laptop |
| Ketua | Approve, read the state of the institution, chair the management review | Weekly, a few minutes at a time | Phone |
| Quality assurance unit (LPM) | Run monitoring, audit, surveys, management review, accreditation, the list of obligations | Daily | Desktop |
| Holder of the planning function | Enter plans, indicators, and targets as adopted | Weeks around adoption, then per period | Desktop |
| Internal auditor | Review self-assessments, score, record and verify findings | A few weeks a year | Laptop |
| Secretariat, as administrator of organization data | Keep units, positions, people, register, decrees, and programs correct | Daily | Desktop |
| System administrator | Grant roles and recorder rights, register applications, investigate | Rarely | Desktop |

## People without an account

| Stakeholder | Relation | How they are served |
|---|---|---|
| Assessors and external auditors | Read evidence | Export packages on the accreditation site (Access review R1) |
| The Foundation (Yayasan) | Issues decrees, approves standards | Its decisions are recorded here by an administrator or the quality assurance unit |
| Partners, speakers, guests | Named as outside participants or parties | Entered as data only |
| Students | Subjects of satisfaction surveys; interviewed by assessors | Survey results are recorded here; the interview page is shown in SILINCAH, which reads it from this application (Module 14) |
| Alumni, employers | Subjects of satisfaction surveys | Only the results are recorded |

Senate members are employees and sign in as such. The Senate's considerations are recorded as documents; there is no Senate screen.

## Others

| Stakeholder | Interest |
|---|---|
| Ministry, accreditation bodies | Set rules and formats; receive exports through their own portals |
| Other applications (SILINCAH, Tawqi, later HRIS) | Read units, holders, and interview material, send documents, sign. Served by the API (Module 11) |
| Whoever installs and operates the application | Deployment, backup, configuration. No screens beyond the system administrator's |
| Developers and students reading the repository | Code and documents that can be followed |

## What this institution's size means for the screens

1. **One person, several roles.** There are few administrative staff, and officials hold more than one position. A menu built for one role at a time would fail most of its users; the screens must add up for a combination.
2. **Most people come rarely.** Only the secretariat and the quality assurance unit work here daily. Everyone else forgets the way between visits, so their work must come to them: a list of what to do, with a link to the exact page.
3. **The people with the least time decide.** An approval or review has to be complete on one page and readable on a phone.
4. **The institution will grow into a university.** Unit heads and recorders will multiply, the administrators will not. What administrators do today for small units will move to recorders.

## Conflicting interests

| Between | Conflict | Position taken by the modules |
|---|---|---|
| Quality assurance and unit heads | One wants complete evidence, the other wants less entry work | Evidence is recorded once with the activity and cited everywhere else |
| Secretariat and units | Control over wording against speed | A unit drafts, a named reviewer approves, the secretariat submits |
| Openness and personal data | Employees should be able to look things up; decrees and evidence hold personal data | Records are open to employees, files only to their readers |

## To confirm

- Frequency and device per group: ask one person of each group.

Confirmed 12 Dec 2026: the Ketua and the Wakil Ketua work in the application themselves, not through a secretary. Nobody approves on their behalf except a Plh or Plt.
