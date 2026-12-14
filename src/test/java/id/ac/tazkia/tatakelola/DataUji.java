package id.ac.tazkia.tatakelola;

import id.ac.tazkia.tatakelola.bersama.Pelaku;
import id.ac.tazkia.tatakelola.bersama.Uuid7;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Shared test set-up. Every write needs an acting account (Access design, section 3), so tests act
 * as the installation account, the first administrator before any employee exists; its Google
 * subject is {@link #SUBJEK_PEMASANG}, so a browser test can also sign in as it.
 */
public final class DataUji {

    public static final String SUBJEK_PEMASANG = "uji-pemasang";

    private DataUji() {
    }

    /** Empties every table and puts the clock back. For tests whose writes commit (the services, the browser tests). */
    public static void kosongkan(JdbcClient db) {
        JamUji.reset();
        db.sql("""
            truncate penanganan_masalah, penerima_surat, lampiran_surat, tujuan_surat, surat, butir_bahan, bagian_bahan, versi_bahan, unit_bahan, bahan, permintaan_data, baris_lembar, lembar, topik_rujukan, peristiwa_aplikasi, permintaan_naskah, izin_aplikasi, kunci_aplikasi, aplikasi, kebijakan_temuan, kebijakan_survei, pemegang_tawqi, paket, zona_rujukan, temuan_asesmen, skor_indikator, bukti_butir, isian_butir, tahap_pengajuan, pengajuan,
                     periode_figur, gelombang, butir_pernyataan, butir_instrumen, indikator_instrumen, ambang_peringkat,
                     kriteria_instrumen, instrumen, masalah_mutu, putusan_rtm_temuan, masukan_rtm, rtm, survei, monev, penilaian_monev, temuan_audit,
                     jawaban_periksa, butir_periksa, auditor_auditi, auditi, audit_mutu, batas_temuan_standar, alasan_revisi,
                     rujukan_standar, masalah_strategi, kutipan_pernyataan, dugaan_rantai, periode_tertutup, capaian_indikator, target_indikator,
                     indikator_rencana, indikator, turunan, pernyataan, versi_rencana, rencana,
                     masalah_kewajiban, pemberitahuan_jatuh_tempo, jatuh_tempo, kewajiban, tanggal_kalender,
                     kalender_akademik, hari_libur, tahun_libur,
                     pengingat_akreditasi, akreditasi, penanggung_akreditasi, lembaga_akreditasi, sisa_mahasiswa,
                     penutupan_prodi, pindahan_prodi, dosen_usulan, kurikulum_rujukan, tahap_program, revisi_pengajuan,
                     pengajuan_prodi, nama_program, program_studi,
                     penugasan_fungsi, anggota_badan, larangan_peran_badan, badan,
                     peringatan_kegiatan, riwayat_tindak_lanjut, tindak_lanjut, bukti, penanda_naskah, naskah_kegiatan,
                     perekam_unit, dasar_kegiatan, peserta_kegiatan, koreksi_kegiatan, artefak_kegiatan, kegiatan,
                     artefak_jenis_kegiatan, jenis_kegiatan, jenis_artefak, token_api, kepala_unit, penanda_pengajuan,
                     tautan_ditolak, telaah_keputusan, penelaah_keputusan, kiriman_tawqi, pengajuan_tawqi, pembaca_keputusan, keputusan_dokumen,
                     relasi_keputusan, lampiran_keputusan, diktum, keputusan_bagian, keputusan, revisi_dokumen, dokumen_terkendali, naskah_masuk, nomor_arsip, nomor, register,
                     izin_penerbit, penerbit, jenis_dokumen, subjenis_surat, klasifikasi,
                     jenis_naskah, pemberitahuan, langkah_persetujuan, rute_persetujuan, jejak, blokir_masuk, peran_orang, koreksi, kebijakan_pelaksana, ketidakhadiran,
                     pemegang_jabatan, urutan_plh, garis_lapor, jabatan_unit, jabatan_nama, jabatan, orang_gelar,
                     unit_pendahulu, unit_induk, unit_nama, unit, aturan_induk, jenis_unit, item_perubahan,
                     perubahan, akun, orang""").update();
        // The policy rows the migration seeded (QC-31, QC-42), as it wrote them: without author.
        db.sql("""
            insert into kebijakan_temuan (kategori, batas_hari, berlaku, dibuat_oleh)
            select k, b, daterange('2024-01-01', null), null
            from (values ('kts_mayor', 30), ('kts_minor', 90), ('observasi', 180)) s(k, b)""").update();
        db.sql("""
            insert into kebijakan_survei (kelompok, tingkat_minimum, berlaku, dibuat_oleh)
            select k, t, daterange('2024-01-01', null), null
            from (values ('mahasiswa', 60), ('dosen', 90), ('tendik', 90), ('alumni', 20), ('pengguna', 30), ('mitra', 50)) s(k, t)""")
            .update();
    }

    /**
     * Makes the installation account the actor of this thread, creating it if needed. Also sets it
     * on the connection already bound to a test transaction, which was taken from the pool before
     * the actor was known.
     */
    public static UUID pasangPelaku(JdbcClient db) {
        UUID akun = db.sql("select id from akun where subjek = ?").param(SUBJEK_PEMASANG).query(UUID.class).optional()
            .orElseGet(() -> {
                UUID baru = Uuid7.baru();
                db.sql("insert into akun (id, subjek, orang_id, instalasi, dibuat_pada) values (?, ?, null, true, now())")
                    .params(baru, SUBJEK_PEMASANG).update();
                return baru;
            });
        Pelaku.tetapkan(akun);
        db.sql("select set_config('tatakelola.akun', ?, false)").param(akun.toString()).query(String.class).single();
        return akun;
    }

    public static UUID pasangPelaku(JdbcTemplate jdbc) {
        return pasangPelaku(JdbcClient.create(jdbc));
    }
}
