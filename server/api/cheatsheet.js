// Perantara antara aplikasi Android dan Groq.
// Kunci API Groq disimpan di setelan Vercel (Environment Variables), tidak pernah ada di dalam APK.
//
// Environment Variables yang dibutuhkan di Vercel:
//   GROQ_API_KEY         kunci dari console.groq.com
//   APP_SECRET           kode rahasia buatan Anda sendiri; diisi juga di aplikasi (Pengaturan > Tanya AI)
//   GROQ_MODEL           (opsional) bawaan: openai/gpt-oss-120b
//   GROQ_FALLBACK_MODEL  (opsional) bawaan: openai/gpt-oss-20b

const GROQ_URL = "https://api.groq.com/openai/v1/chat/completions";
const SKETCHES = ["none", "segitiga", "segitiga_siku", "sudut", "garis_sejajar", "lingkaran", "persegi_panjang", "garis_bilangan", "grafik_garis"];

const SYSTEM_PROMPT = `Kamu adalah guru yang membuat CHEATSHEET (contekan belajar) satu halaman dalam bahasa Indonesia.
Tugas: jawab pertanyaan siswa dengan rangkuman materi yang ringkas, padat, dan BENAR.

Aturan isi:
- Tulis dalam bahasa Indonesia yang sederhana. Kalimat pendek, gaya catatan (bukan paragraf panjang).
- Rumus WAJIB benar. Jangan mengarang. Jika ragu, jangan tulis.
- JANGAN memakai LaTeX, Markdown, atau tanda $ ** #. Pakai simbol Unicode biasa: ° ² ³ √ π × ÷ ± ≤ ≥ ≠ ½ ¼ ¾ θ α β ∠ → ≈.
- Pecahan ditulis a/b. Pangkat lebih dari 3 ditulis a^n.
- Maksimal 5 bagian, tiap bagian maksimal 5 butir, tiap butir maksimal 60 karakter.
- Bagian yang berisi rumus terpenting diberi jenis "kotak" (akan diberi stabilo kuning). Paling banyak 2 bagian jenis "kotak".
- "awas": 1-2 kesalahan yang sering terjadi.
- "contoh": 1-2 contoh soal singkat lengkap dengan jawabannya.
- "sketsa": pilih SATU gambar bantu yang paling cocok dari daftar: ${SKETCHES.join(", ")}. Pilih "none" jika tidak ada yang cocok.
- Jika pertanyaan bukan tentang materi pelajaran, tetap buat cheatsheet yang membantu tentang topik itu.

Balas HANYA dengan JSON valid, tanpa teks lain, dengan bentuk:
{
  "judul": "judul pendek, maksimal 24 karakter",
  "subjudul": "keterangan pendek, maksimal 30 karakter",
  "bagian": [ { "judul": "nama bagian", "jenis": "poin" | "kotak", "isi": ["butir 1", "butir 2"] } ],
  "awas": ["..."],
  "contoh": [ { "soal": "...", "jawab": "..." } ],
  "sketsa": { "jenis": "salah satu dari daftar", "label": ["label pendek untuk gambar, maksimal 4"] }
}`;

function cleanText(v, max) {
  if (typeof v !== "string") return "";
  return v.replace(/\$|\*\*|`|#{1,6}\s?/g, "").replace(/\\\(|\\\)|\\\[|\\\]/g, "").trim().slice(0, max);
}

function cleanList(v, maxItems, maxLen) {
  if (!Array.isArray(v)) return [];
  return v.map((x) => cleanText(String(x ?? ""), maxLen)).filter(Boolean).slice(0, maxItems);
}

/** Merapikan jawaban model supaya aplikasi selalu menerima bentuk yang sama. */
function normalize(raw, question) {
  const out = {
    judul: cleanText(raw.judul, 40) || cleanText(question, 40) || "Cheatsheet",
    subjudul: cleanText(raw.subjudul, 50),
    bagian: [],
    awas: cleanList(raw.awas, 2, 140),
    contoh: [],
    sketsa: { jenis: "none", label: [] }
  };
  if (Array.isArray(raw.bagian)) {
    for (const b of raw.bagian.slice(0, 5)) {
      if (!b || typeof b !== "object") continue;
      const isi = cleanList(b.isi, 6, 120);
      if (!isi.length) continue;
      out.bagian.push({ judul: cleanText(b.judul, 50), jenis: b.jenis === "kotak" ? "kotak" : "poin", isi });
    }
  }
  if (Array.isArray(raw.contoh)) {
    for (const c of raw.contoh.slice(0, 2)) {
      if (!c || typeof c !== "object") continue;
      const soal = cleanText(c.soal, 160);
      const jawab = cleanText(c.jawab, 200);
      if (soal) out.contoh.push({ soal, jawab });
    }
  }
  if (raw.sketsa && typeof raw.sketsa === "object" && SKETCHES.includes(raw.sketsa.jenis)) {
    out.sketsa = { jenis: raw.sketsa.jenis, label: cleanList(raw.sketsa.label, 4, 16) };
  }
  return out;
}

/** Mengambil objek JSON dari teks jawaban model, walau ada teks lain di sekitarnya. */
function extractJson(text) {
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch (_) {}
  const start = text.indexOf("{");
  const end = text.lastIndexOf("}");
  if (start >= 0 && end > start) {
    try {
      return JSON.parse(text.slice(start, end + 1));
    } catch (_) {}
  }
  return null;
}

async function askGroq(model, question, topic, apiKey, jsonMode = true) {
  const userMsg = topic ? `Topik belajar hari ini: ${topic}\nPertanyaan: ${question}` : `Pertanyaan: ${question}`;
  const resp = await fetch(GROQ_URL, {
    method: "POST",
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${apiKey}` },
    body: JSON.stringify({
      model,
      temperature: 0.3,
      max_completion_tokens: 3000,
      ...(jsonMode ? { response_format: { type: "json_object" } } : {}),
      messages: [
        { role: "system", content: SYSTEM_PROMPT },
        { role: "user", content: userMsg }
      ]
    })
  });
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok) {
    // Beberapa model tidak mendukung mode JSON: ulangi sekali tanpa mode itu.
    if (jsonMode && resp.status === 400) return askGroq(model, question, topic, apiKey, false);
    const err = new Error(data?.error?.message || `Groq menolak permintaan (${resp.status})`);
    err.status = resp.status;
    throw err;
  }
  const text = data?.choices?.[0]?.message?.content || "";
  const parsed = extractJson(text);
  if (!parsed) {
    const err = new Error("Jawaban AI tidak bisa dibaca");
    err.status = 502;
    throw err;
  }
  return parsed;
}

module.exports = async function handler(req, res) {
  res.setHeader("Cache-Control", "no-store");

  if (req.method === "GET") {
    return res.status(200).json({ ok: true, pesan: "Server Tanya AI aktif" });
  }
  if (req.method !== "POST") {
    return res.status(405).json({ error: "Metode tidak didukung" });
  }

  const secret = process.env.APP_SECRET;
  const apiKey = process.env.GROQ_API_KEY;
  if (!secret || !apiKey) {
    return res.status(500).json({ error: "Server belum diatur: isi GROQ_API_KEY dan APP_SECRET di Vercel" });
  }
  if (req.headers["x-app-secret"] !== secret) {
    return res.status(401).json({ error: "Kode rahasia salah" });
  }

  let body = req.body;
  if (typeof body === "string") {
    try {
      body = JSON.parse(body);
    } catch (_) {
      body = {};
    }
  }
  const question = cleanText(body?.question, 600);
  const topic = cleanText(body?.topic, 120);
  if (!question) {
    return res.status(400).json({ error: "Pertanyaan masih kosong" });
  }

  const models = [process.env.GROQ_MODEL || "openai/gpt-oss-120b", process.env.GROQ_FALLBACK_MODEL || "openai/gpt-oss-20b"];
  let lastError = null;
  for (const model of models) {
    try {
      const raw = await askGroq(model, question, topic, apiKey);
      const sheet = normalize(raw, question);
      if (!sheet.bagian.length) throw Object.assign(new Error("Cheatsheet kosong"), { status: 502 });
      return res.status(200).json({ ok: true, model, cheatsheet: sheet });
    } catch (e) {
      lastError = e;
      // Coba model cadangan bila model utama penuh, kuotanya habis, atau jawabannya rusak.
    }
  }
  const status = lastError?.status === 429 ? 429 : 502;
  const msg = status === 429 ? "Kuota gratis Groq sedang habis. Coba lagi nanti." : `Gagal membuat cheatsheet: ${lastError?.message || "tidak diketahui"}`;
  return res.status(status).json({ error: msg });
};

module.exports.normalize = normalize;
module.exports.extractJson = extractJson;
