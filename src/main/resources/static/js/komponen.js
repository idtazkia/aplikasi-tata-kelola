/*
 * Alpine components. The CSP build of Alpine evaluates no inline code: every x-data names a
 * component registered here, and handlers name its methods. Values a component needs from the
 * server come from data-* attributes rendered by Thymeleaf.
 */
document.addEventListener('alpine:init', () => {

    // A form that asks before it submits: <form x-data="konfirmasi" data-pesan="..." x-on:submit="tanya">.
    Alpine.data('konfirmasi', () => ({
        tanya(event) {
            if (!window.confirm(this.$el.dataset.pesan)) {
                event.preventDefault()
            }
        }
    }))

    // The body of a letter: blocks in order, each a kind and plain text (Module 15 L2). The first
    // ones come as JSON from data-awal; every block is submitted as blokTipe, blokPenomoran, blokTeks.
    const PETUNJUK = {
        paragraf: 'Teks biasa.',
        daftar: 'Satu butir per baris.',
        rincian: 'Satu baris per rincian, ditulis label: nilai. Contoh: Hari: Senin.',
        tabel: 'Baris pertama berisi judul kolom. Sel dipisahkan tanda |, atau tempel dari lembar kerja.'
    }
    Alpine.data('blok', () => ({
        daftar: [],
        urut: 0,
        init() {
            JSON.parse(this.$el.dataset.awal).forEach(b => this.daftar.push({ kunci: this.urut++, ...b }))
        },
        tambah() {
            this.daftar.push({ kunci: this.urut++, tipe: 'paragraf', penomoran: 'angka', teks: '' })
        },
        naik() {
            const i = this.daftar.indexOf(this.item)
            if (i > 0) {
                this.daftar.splice(i - 1, 0, this.daftar.splice(i, 1)[0])
            }
        },
        turun() {
            const i = this.daftar.indexOf(this.item)
            if (i < this.daftar.length - 1) {
                this.daftar.splice(i + 1, 0, this.daftar.splice(i, 1)[0])
            }
        },
        buang() {
            this.daftar.splice(this.daftar.indexOf(this.item), 1)
        },
        berupaDaftar() {
            return this.item.tipe === 'daftar'
        },
        petunjuk() {
            return PETUNJUK[this.item.tipe]
        }
    }))

    // An ordered choice from a list, e.g. the Plh stand-ins of a position in order. The options
    // are the <option>s of the <select> inside; the order chosen is submitted as repeated hidden
    // inputs named data-nama, first to last.
    Alpine.data('urutan', () => ({
        opsi: [],
        terpilih: [],
        pilihan: '',
        nama: '',
        init() {
            this.nama = this.$el.dataset.nama
            this.opsi = Array.from(this.$el.querySelectorAll('select option'))
                .filter(o => o.value !== '')
                .map(o => ({ id: o.value, label: o.textContent.trim() }))
            const awal = (this.$el.dataset.awal || '').split(',').filter(v => v !== '')
            this.terpilih = awal.map(id => this.opsi.find(o => o.id === id)).filter(o => o !== undefined)
        },
        tambah() {
            const o = this.opsi.find(x => x.id === this.pilihan)
            if (o !== undefined && !this.terpilih.some(x => x.id === o.id)) {
                this.terpilih.push(o)
            }
            this.pilihan = ''
        },
        naik() {
            const i = this.terpilih.indexOf(this.item)
            if (i > 0) {
                this.terpilih.splice(i - 1, 0, this.terpilih.splice(i, 1)[0])
            }
        },
        turun() {
            const i = this.terpilih.indexOf(this.item)
            if (i < this.terpilih.length - 1) {
                this.terpilih.splice(i + 1, 0, this.terpilih.splice(i, 1)[0])
            }
        },
        buang() {
            this.terpilih.splice(this.terpilih.indexOf(this.item), 1)
        }
    }))
})

// Content swapped in by HTMX gets its Alpine components started.
document.addEventListener('htmx:afterSettle', (event) => {
    if (window.Alpine && event.detail.target) {
        Alpine.initTree(event.detail.target)
    }
})

// Anti-forgery token on every HTMX request (ACC-31). Forms already carry it as a hidden field;
// this covers requests that do not come from a form.
document.addEventListener('htmx:configRequest', (event) => {
    const token = document.querySelector('meta[name="csrf-token"]');
    const header = document.querySelector('meta[name="csrf-header"]');
    if (token && header) {
        event.detail.headers[header.content] = token.content;
    }
});

// On a phone a table becomes one block per row (css/app.css); each value then needs its column's
// name. A table with merged cells, the calendar, and a table in its own scrolling box stay tables.
function namaiKolom(akar) {
    akar.querySelectorAll('main table:not(.bulan)').forEach(t => {
        if (t.closest('.gulir') || t.querySelector('[colspan], [rowspan]') || t.tHead === null) {
            return
        }
        const kolom = Array.from(t.tHead.rows[0].cells).map(c => c.textContent.trim())
        Array.from(t.tBodies).forEach(b => Array.from(b.rows).forEach(r => Array.from(r.cells).forEach((c, i) => {
            c.dataset.kolom = kolom[i]
        })))
        t.classList.add('susun')
    })
}
document.addEventListener('DOMContentLoaded', () => namaiKolom(document))
document.addEventListener('htmx:afterSettle', () => namaiKolom(document))

// A form that was refused comes back with what was typed (PemeriksaTindakan). Files cannot be put
// back; the browser does not allow it.
document.addEventListener('DOMContentLoaded', () => {
    const t = document.getElementById('isian-kembali')
    if (t === null) {
        return
    }
    const form = Array.from(document.querySelectorAll('main form'))
        .find(f => new URL(f.action).pathname === t.dataset.alamat)
    if (form === undefined) {
        return
    }
    const isian = JSON.parse(t.dataset.isian)
    const urut = {}
    Array.from(form.elements).filter(e => e.name !== '' && e.type !== 'hidden' && e.type !== 'file').forEach(e => {
        const nilai = isian[e.name]
        if (e.type === 'checkbox' || e.type === 'radio') {
            e.checked = nilai !== undefined && nilai.includes(e.value)
        } else if (e.multiple) {
            Array.from(e.options).forEach(o => { o.selected = nilai !== undefined && nilai.includes(o.value) })
        } else if (nilai !== undefined) {
            urut[e.name] = (urut[e.name] ?? -1) + 1
            if (nilai[urut[e.name]] !== undefined) {
                e.value = nilai[urut[e.name]]
            }
        }
        e.dispatchEvent(new Event('change', { bubbles: true }))
    })
})

// Fields that only one choice needs: <div data-bila="metode=hitung lapor"> shows while the field
// "metode" of its form holds one of the values. A hidden part is not sent.
function tampilkanBila(form) {
    form.querySelectorAll('[data-bila]').forEach(d => {
        const [nama, nilai] = d.dataset.bila.split('=')
        const tampil = nilai.split(' ').includes(new FormData(form).get(nama))
        d.hidden = !tampil
        d.querySelectorAll('input, select, textarea').forEach(e => { e.disabled = !tampil })
    })
}
document.addEventListener('DOMContentLoaded', () => {
    new Set(Array.from(document.querySelectorAll('[data-bila]')).map(d => d.closest('form'))).forEach(f => {
        tampilkanBila(f)
        f.addEventListener('change', () => tampilkanBila(f))
    })
})

// Choosing several from a list: <fieldset class="pilih"> with checkboxes in ".daftar". It says how
// many and which are chosen, since a long list scrolls, and gets a search field when it is long.
const DAFTAR_PANJANG = 8
document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('fieldset.pilih').forEach(p => {
        const baris = Array.from(p.querySelectorAll('.daftar label'))
        if (baris.length === 0) {
            return
        }
        const daftar = p.querySelector('.daftar')
        const judul = p.querySelector('legend').textContent.trim()
        const terpilih = document.createElement('p')
        terpilih.className = 'terpilih'
        terpilih.setAttribute('aria-live', 'polite')
        daftar.after(terpilih)
        const hitung = () => {
            const nama = baris.filter(b => b.querySelector('input').checked).map(b => b.textContent.trim())
            terpilih.textContent = nama.length === 0 ? 'Belum ada yang dipilih.' : nama.length + ' dipilih: ' + nama.join('; ')
        }
        daftar.addEventListener('change', hitung)
        hitung()
        if (baris.length <= DAFTAR_PANJANG) {
            return
        }
        const cari = document.createElement('input')
        cari.type = 'search'
        cari.placeholder = 'Cari'
        cari.setAttribute('aria-label', 'Cari pada ' + judul)
        const kosong = document.createElement('p')
        kosong.className = 'petunjuk'
        kosong.textContent = 'Tidak ada yang cocok.'
        kosong.hidden = true
        daftar.before(cari)
        daftar.append(kosong)
        cari.addEventListener('input', () => {
            const kata = cari.value.trim().toLowerCase()
            baris.forEach(b => { b.hidden = !b.textContent.toLowerCase().includes(kata) })
            kosong.hidden = baris.some(b => !b.hidden)
        })
        // Enter in the search field would send the form.
        cari.addEventListener('keydown', e => {
            if (e.key === 'Enter') {
                e.preventDefault()
            }
        })
    })
})

// The menu on a narrow screen: the button of the header opens and closes it.
document.addEventListener('DOMContentLoaded', () => {
    const tombol = document.querySelector('.buka-menu')
    if (tombol) {
        tombol.addEventListener('click', () => {
            const terbuka = document.getElementById('menu').classList.toggle('terbuka')
            tombol.setAttribute('aria-expanded', String(terbuka))
        })
    }
})
