package com.kejaksaan.reminder.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * Satu record Perkara (kasus) dari backend.
 * Sesuaikan field tambahan dengan struktur tabel Laravel Anda.
 */
public class Perkara {

    @SerializedName("id")
    private int id;

    @SerializedName("nomor_perkara")
    private String nomorPerkara;

    @SerializedName("tahap_saat_ini")
    private String tahapSaatIni;

    @SerializedName("status_saat_ini")
    private String statusSaatIni;

    @SerializedName("penyidik")
    private String penyidik;

    @SerializedName("jaksa")
    private String jaksa;

    @SerializedName("jaksas")
    private List<JaksaItem> jaksas;

    @SerializedName("tersangkas")
    private List<Tersangka> tersangkas;

    @SerializedName("active_reminder")
    private Reminder activeReminder;

    @SerializedName("reminders")
    private List<Reminder> reminders;

    public int getId() { return id; }

    public String getNomorPerkara() { return nomorPerkara; }

    public String getTahapSaatIni() { return tahapSaatIni; }

    public String getStatusSaatIni() { return statusSaatIni; }

    public String getPenyidik() { return penyidik; }

    public String getJaksa() { return jaksa; }

    public List<JaksaItem> getJaksas() { return jaksas; }

    public List<Tersangka> getTersangkas() { return tersangkas; }

    public Reminder getActiveReminder() { return activeReminder; }

    public List<Reminder> getReminders() { return reminders; }

    /**
     * Mengambil daftar nama Jaksa penanggung jawab dari array `jaksas`,
     * fallback ke field string `jaksa` jika ada, atau null jika belum ditunjuk.
     */
    public String getJaksaNames() {
        if (jaksas != null && !jaksas.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (JaksaItem item : jaksas) {
                if (item != null && item.getName() != null && !item.getName().trim().isEmpty()) {
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(item.getName().trim());
                }
            }
            if (sb.length() > 0) {
                return sb.toString();
            }
        }
        if (jaksa != null && !jaksa.trim().isEmpty() && !"-".equals(jaksa.trim())) {
            return jaksa.trim();
        }
        return null;
    }

    public boolean hasAssignedJaksa() {
        return getJaksaNames() != null;
    }

    /**
     * Mengambil ringkasan status reminder aktif pada perkara ini (jika disertakan oleh backend).
     */
    public String getReminderStatusSummary() {
        Reminder target = activeReminder;
        if (target == null && reminders != null && !reminders.isEmpty()) {
            for (Reminder r : reminders) {
                if (r != null && r.isActive()) {
                    target = r;
                    break;
                }
            }
            if (target == null) {
                target = reminders.get(0);
            }
        }
        if (target == null) return null;

        StringBuilder sb = new StringBuilder();
        if (target.getStatusUrgensi() != null && !target.getStatusUrgensi().trim().isEmpty()) {
            sb.append(target.getStatusUrgensi().trim());
        } else if (target.getJenisReminder() != null && !target.getJenisReminder().trim().isEmpty()) {
            sb.append(target.getJenisReminder().trim());
        }
        if (target.hasDeadline()) {
            String dl = target.getDeadline().trim();
            if (dl.contains("T")) dl = dl.substring(0, dl.indexOf("T"));
            if (sb.length() > 0) sb.append(" • ");
            sb.append("Tenggat: ").append(dl);
        }
        return sb.length() > 0 ? sb.toString() : null;
    }

    public String getTersangkaNames() {
        if (tersangkas != null && !tersangkas.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < tersangkas.size(); i++) {
                sb.append(tersangkas.get(i).getNama());
                if (i < tersangkas.size() - 1) {
                    sb.append(", ");
                }
            }
            return sb.toString();
        }
        return "-";
    }

    public static class JaksaItem {
        @SerializedName("id")
        private int id;

        @SerializedName("name")
        private String name;

        public int getId() { return id; }
        public String getName() { return name; }
    }
}