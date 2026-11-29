CREATE TABLE IF NOT EXISTS activations (
  serial   TEXT PRIMARY KEY,           -- nomor seri 8 hex dari kode v2
  device   TEXT NOT NULL,              -- ID perangkat (hash) yang mengaktifkan
  first_at INTEGER NOT NULL,           -- epoch ms aktivasi pertama
  last_at  INTEGER NOT NULL,           -- epoch ms aktivasi terakhir
  revoked  INTEGER NOT NULL DEFAULT 0  -- 1 = dicabut
);
