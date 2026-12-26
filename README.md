# Boat Stopwatch v1.2.0 (Fabric 1.21.11) — LimitCY Studio

Mod client-side Minecraft Fabric untuk **lomba speed boat** dengan urutan finish (`#1 Juara`, `#2`, `#3`...), nama pemain, tag `DNF`, **sync multi-panitia lewat Firebase Realtime Database**, dan **kirim hasil langsung ke Discord Webhook**.

## Fitur Baru v1.2.0
- **Mode Urutan Finish Speed Boat** (bukan *Best Lap*): mencatat siapa duluan finish, waktu total dari start, dan gap selisih dari Juara `#1`.
- **Input Nama Pemain & Tag DNF**: langsung di tab **Hasil Finish** (`Nama` / `DNF`).
- **Pilih Ronde**: `Heat 1`, `Heat 2`, `Semifinal`, `Final` langsung di Dashboard.
- **Countdown Bisa Diatur**: `3s`, `5s`, atau `10s` di tab Pengaturan.
- **Sync Multi-Panitia (Firebase RTDB)**: isi **Firebase DB URL** dan **Room Code** di tab Pengaturan (otomatis sync setiap 2 detik, nol dependency tambahan).
- **Kirim Hasil ke Discord**: isi **Discord Webhook URL** di tab Pengaturan, lalu klik **Kirim Discord** di tab Hasil Finish untuk mengirim *embed* rapi.
