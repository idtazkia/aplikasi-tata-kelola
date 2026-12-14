# Module 16: Discrepancies — requirements

One page, *Perlu dibereskan*, for what is wrong or missing in the recorded data, and what was decided about it. Before it, each check stood on the page of its own module, and three had no page: an archive number without a signed copy, a decree cited but never loaded, and an employee's missing NIP or phone.

## Finding

- **DQ-01** The page lists, from every module, per kind:

  | Kind | Problem | Source |
  |---|---|---|
  | Dasar tidak berlaku lagi | A unit, position or holding in effect whose decree expired or was revoked | DEC-32 |
  | Segera berakhir | A decree or a term near its end | DEC-23 |
  | Nomor ganda | An old number on more than one document | REG-50 |
  | Salinan tidak ada atau tidak terbaca | An old number whose signed copy the archive lacks or cannot be read, until a decree with that number is imported | REG-50 |
  | Nomor tanpa file | A number reserved longer than the limit | REG-22 |
  | SK belum dimuat | A change set in force that cites a decree, not linked to one in the archive | DEC-41 |
  | Tanpa SK | A change set with facts in effect whose basis is not a decree; one line per change set | ORG-20a |
  | Jabatan kosong | A position without a definitive or acting (Plt) holder | ORG-18 |
  | Melebihi batas masa jabatan | A Plh or consecutive terms past the policy | ORG-12c, ORG-15 |
  | Data pegawai belum lengkap | An employee whose NIP or phone holds no digit | — |
  | Dicatat manual | Written down by the administrator (DQ-14) | — |

- **DQ-02** Problems are computed from the data on every visit. One is gone as soon as the data is right; nobody marks it as done.
- **DQ-03** Each problem says what is wrong, how it is put right, and leads to the record. The list is filtered by kind, with counts, and by the person responsible.
- **DQ-04** Findings in plans stay on *Temuan rencana* and differences with Tawqi on *Pemeriksaan Tawqi*, which calls Tawqi; the page links to both.

## Deciding

- **DQ-10** The administrator of organization data gives a problem to an employee with a deadline. The employee is notified and sees it on the home page.
- **DQ-11** A problem that correct data cannot remove (duplicate number, lost copy, decree never issued, limit passed, written down by hand) is closed with a reason and, if there is one, the supporting document. Any other kind cannot be closed: it ends when the data is right.
- **DQ-12** A closed problem shows its reason, who closed it and when, and can be opened again with a reason.
- **DQ-13** The person responsible reads and closes the problem given to them, without seeing the list. Putting the data right needs the permission for that data.
- **DQ-14** The administrator writes down a problem the application cannot find, such as two decrees that state a different NIP for one person.
- **DQ-15** Giving, closing, opening, and writing down are recorded in the audit trail.

## Home page

- **DQ-21** The administrator sees one line with the number of problems nobody is responsible for; the person responsible sees each problem with its deadline.
