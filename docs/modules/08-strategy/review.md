# Module 8: Strategy and indicators — requirements review

Record of the product owner's review of the Strategy and indicators requirements, 11 Dec 2026, question by question.

## R1. The current documents and the revision of the chain

> I plan to re-evaluate the whole chain. Then issue a new complete set which is aligned all the way from the Statuta, VMTS, Renstra, etc to IKU/IKT, RPS, and evidence. Take the current docs as is, maybe record only. But expect immediate revision with bidirectional chain. For test seed data, I think better we produce new set with both broken link and complete link to see how the app handles them.

**Decided.**

- The current statute appendix, RIP, Renstra, and Renja are recorded as they are, gaps included; they are the record of what was in force, not a base to edit (STR-60).
- A revised set, aligned from the statute down to IKU/IKT, curriculum, and evidence, follows right after. The application must take a whole new set as drafts, check it before adoption, and adopt it plan by plan (STR-14). The chain starts at the statute (STR-02).
- The chain reaches curriculum (CPL, RPS); how the link is held is a new question, Q8.
- Tests use an invented chain with one complete branch and one break of each checked kind (STR-61).

**Changed.** STR-02, STR-14 (new), STR-60, STR-61 (new), Q8 (new).

## R2. How realization is measured

**Decided as proposed.** Each indicator states one method: computed from this application's records, reported by its person in charge with evidence, or from another application (reported until that application is integrated). An indicator without a method is a gap (STR-13, STR-21).

## R3. Plan levels

The product owner asked for common practice before deciding. Found:

- BAN-PT's institutional instrument asks for a long-term (15–25 years), medium-term (4–5 years), and short-term (1 year) development plan, each with indicators and targets; LLDIKTI VI material asks that the yearly operational plan (Renop) be kept in step with the KPIs.
- Indonesian universities plan RIP → Renstra → Renop, with the budget (RKAT) attached to the Renop; faculty and unit Renop are drawn from the Renstra. "Renja" and "Renop" name the same yearly level.
- University planning offices abroad (UGA, Penn State) and EAB: each unit's plan has goals that support the institution's, each goal a KPI with a named data source and yearly targets; unit reports roll up; units are not asked to cover every institutional priority.

**Decided.** Three kinds of plan: RIP, Renstra, and a yearly Renop per unit. The institution's Renja is the Renop of the institution unit. A unit's plan lines derive from Renstra programs or from its parent unit's Renop; a unit covers only what applies to it.

**Changed.** Glossary (plan, plan line), STR-02, STR-10, STR-14, STR-42 and STR-43 (new), STR-60.

## R4. Who maintains the institution's plans

**Decided as proposed.** The administrator of organization data and whoever carries a new function `perencanaan` (Module 1), assigned by change set, as for the obligations list (Module 7, R4).

## R5. Adoption of a unit's Renop

**Decided as proposed.** The head of a unit prepares its Renop; the head of the parent unit approves it in the application (ADR-0005), without a decree. The RIP, the Renstra, and the institution's Renop are adopted by decree (STR-03).

## R6. Targets per unit and roll-up

**Decided as proposed.** A target may be set for any unit. Each indicator states its aggregation rule from units to their parent (sum, weighted average with its weight, minimum, none); the rule is required, with no default (STR-20, STR-23).

## R7. Starting data

Settled by R1: the current documents are recorded as they are (STR-60).

## R8. The link to the curriculum

The product owner asked for common practice, then for a check of the SI and TI curricula.

- Practice (UGM, Budi Luhur, UPH, SIMKOBE, SEVIMA; Rutgers, Wright State): the curriculum side keeps the graduate profile → CPL → CPMK matrix and links its outcomes up to the institution's statements; CPL attainment is measured from grades in the academic system.
- SI and TI curriculum design (§1.2, §6): each program states its own vision and missions, and a matrix maps each program mission to institution missions by number (STMIK-1 to STMIK-6) with paraphrased labels (STMIK-4 is described as "tata kelola pendidikan + standar internasional"; M4 is "tata kelola perguruan tinggi yang baik serta mengajarkan nilai etika dan kepribadian"). TI's matrix has a row PS-TI 6 for a mission its list does not have. SI quotes the institution's vision from the website, not the statute appendix. Profiles map to CPL and CPMK to CPL; nothing maps to the institution's goals, the Renstra, or an IKU. Renstra IKU 1.5 cites CPL-11 without naming the program.

**Decided.** A program's vision and missions are statements of the unit in this application, each deriving from institution statements by code, so a wrong or paraphrased mapping shows as a gap (STR-05, STR-10). Profiles, CPL, CPMK, and RPS stay in the curriculum source and cite the program's statements by code (STR-45). CPL attainment reaches this application as an indicator measured in SILINCAH, cited by program, curriculum version, and CPL code (STR-46).

**Changed.** STR-05 (new), STR-10, STR-45 and STR-46 (new).

## R9. Finding inconsistencies in the chain

> Ok add. And about the one limit, as long as the app provide API endpoint for query, I can give AI access so it can analyze, right?

**Decided.** Three tiers (STR-13): rules refused at entry; gaps and numeric conflicts found by query; suspected duplicates, contradictions, and poor fits judged by a person, who confirms or dismisses each with a reason. A draft set with an open finding cannot be adopted; the current documents are exempt (STR-14). The application calls no AI service: an agent with a person's token reads the chain through the agent API and files suspected findings for a person to judge (STR-15), and checks copies of statements in documents held outside against the canonical text (STR-16).

**Changed.** STR-13, STR-14, STR-15 and STR-16 (new).
