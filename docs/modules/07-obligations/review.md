# Module 7: Obligations — requirements review

Record of the product owner's review of the Obligations requirements, 11 Dec 2026, question by question.

## R1. The academic calendar

> Academic calender is usually prepared by and signed by kabag akademik in stmik. ... signed in tawqi of course.

**Decided.** The Kepala Bagian Akademik prepares the academic calendar; the application knows this as the function `kalender_akademik` (Module 1), assigned to that position by change set, so the code names no position and a reorganization moves it without a release. The calendar is issued in this application and signed in Tawqi as an internal document, through the signing pipeline of Modules 4 and 5. Its dates are the calendar the schedules use. The academic system provides it after the integration phase.

## R2. The fulfilling activity is registered by the application

**Decided as proposed.** A planned activity is registered in the occurrence's unit, with the owner as person in charge, a number of days before the due date. The number is set per obligation and required; there is no default.

## R3. The owner is a position or a function

**Decided as proposed.** Quality assurance duties are owned by the function (Module 1, ORG-09d), the others by a position.

## R4. Who maintains the list

**Decided as proposed.** The administrator of organization data and whoever carries quality assurance for the institution.

## R5. Who is told of a missed occurrence

**Decided as proposed.** The owner, the head of the owner's unit, and whoever carries quality assurance for the unit, once each.

## R6. The starting list

**Decided as proposed.** AMI each year; RTM each year; satisfaction survey each semester with its report, dissemination, and follow-up plans; RPS and lecture contracts each semester; monitoring of lectures each semester; renop each year and renstra every five years; tracer study each year; PDDikti reporting and BKD each semester. MoU renewal waits for a registry of agreements.

**Changed.** Q1 to Q6 decided; OBL-11 (calendar issued and signed), OBL-23 (lead time required per obligation), OBL-50 (starting list).
