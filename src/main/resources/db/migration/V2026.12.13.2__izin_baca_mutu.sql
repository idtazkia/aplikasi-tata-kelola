-- Module 13 step 3: the summary for every employee (UI-20), and who reads the details of audits,
-- reviews, and accreditation rounds (UI-30 to UI-36).
insert into peran_izin (peran, izin, di_menu) values
    ('pegawai', 'LIHAT_RINGKASAN', true),
    ('perekam', 'BACA_MUTU', false),
    ('kepala_unit', 'BACA_MUTU', false),
    ('auditor', 'BACA_MUTU', false),
    ('ketua', 'BACA_MUTU_SEMUA', false),
    ('wakil_ketua', 'BACA_MUTU_SEMUA', false),
    ('penjaminan_mutu', 'BACA_MUTU_SEMUA', false),
    ('admin_organisasi', 'BACA_MUTU_SEMUA', false),
    ('penjaminan_mutu', 'BACA_PAKET', false),
    ('admin_organisasi', 'BACA_PAKET', false),
    ('ketua', 'BACA_KESIAPAN', false),
    ('wakil_ketua', 'BACA_KESIAPAN', false),
    ('penjaminan_mutu', 'BACA_KESIAPAN', false),
    ('admin_organisasi', 'BACA_KESIAPAN', false);
