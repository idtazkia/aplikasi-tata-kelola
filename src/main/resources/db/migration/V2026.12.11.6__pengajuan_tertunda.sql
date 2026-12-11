-- A signer's holding or term ended while a document waited (HOLDER_ENDED, TERM_ENDED): the round
-- ends as 'berakhir' and the document waits for the new signer with its number kept. Resubmission
-- follows readiness (someone exercises the position here and is Tawqi's activated holder), checked
-- when the outcome arrives and by the scheduled check. Why it has not gone yet is kept on the
-- ended round, for the document's page.
alter table pengajuan_tawqi
    add column tertunda_karena text,
    add column diperiksa_pada timestamptz;
