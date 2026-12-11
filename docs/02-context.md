# System context

The application sits among other systems. This diagram shows only what crosses the boundary; what happens inside each system is not shown.

```mermaid
flowchart LR
  officials([Officials])
  staff([Administrative staff])
  lpm([Quality assurance unit])
  assessors([Assessors])

  gov["<b>Aplikasi Tata Kelola</b><br/>organization, positions, register,<br/>decrees, activities, evidence,<br/>quality cycle, accreditation"]

  google["Google Workspace<br/>(login)"]
  tawqi["Tawqi<br/>(digital signing)"]
  siakad["SILINCAH<br/>(academic system)"]
  hris["HRIS<br/>(human resources)"]
  sister["SISTER / PDDikti<br/>(national lecturer and<br/>student databases)"]
  lam["LAM / BAN-PT portals<br/>(accreditation)"]
  siaga["SIAGA<br/>(ministry portal for<br/>study program permits)"]
  site["Accreditation site<br/>(static, per-document addresses;<br/>restricted part behind Cloudflare Access)"]

  officials -->|approve, sign| gov
  staff -->|enter facts, upload evidence| gov
  lpm -->|run the quality cycle| gov
  assessors -->|read evidence| site

  gov -->|authenticate| google
  gov -->|documents to sign| tawqi
  tawqi -->|signed PDF| gov
  siakad -->|request document numbers,<br/>file issued letters| gov
  gov -->|units, position holders| siakad
  gov -->|decrees about employees| hris
  sister -->|lecturer data, publications| gov
  gov -->|export packages| lam
  gov -->|program proposals, revisions| siaga
  gov -->|published exports| site
```

| Neighbour | Direction | What crosses | When it matters |
|---|---|---|---|
| Google Workspace | out | Login (OpenID Connect) | Before the first deployment |
| Tawqi | both | Document to sign; signed PDF and signature status | Decrees module (client of Tawqi's API); setup required on both sides: [tawqi-integration.md](modules/04-decrees/tawqi-integration.md) |
| SILINCAH | both | Document content or number requests in; numbered, signed documents, units, and position holders out. SILINCAH issues no documents of its own after go-live (Register review R5) | Integration phase (this application's API) |
| HRIS | out | Decrees on employment and positions | When the institution joins HRIS |
| SISTER / PDDikti | in | Lecturer data and outputs for indicators | Indicators and accreditation |
| SIAGA | out | Study program proposals and their revisions; the outcome is entered from the permit decree | Study programs module. Submissions are recorded by hand first; the portal has no published API, and the form-filling scripts used for the conversion stay outside this application until reviewed |
| LAM / BAN-PT | out | Report tables and evidence packs in the required format | Accreditation module |
| Accreditation site | out | Evidence and traces exported for assessors, with a permanent address per document; assessors have no account in this application (Access review R1) | Accreditation module |

Integration is always through an API, an event, or an export file. No system reads another system's database.
