package com.kejaksaan.reminder.model;

import com.google.gson.annotations.SerializedName;

/**
 * Ringkasan jumlah perkara per kategori/tahap dari respons GET /api/perkara
 * untuk badge angka pada filter chips Monitoring Kasi PIDUM.
 */
public class PerkaraSummary {

    @SerializedName("total")
    private int total;

    @SerializedName("tanpa_jaksa")
    private int tanpaJaksa;

    @SerializedName("per_tahap")
    private PerTahap perTahap;

    public int getTotal() {
        return total;
    }

    public int getTanpaJaksa() {
        return tanpaJaksa;
    }

    public PerTahap getPerTahap() {
        return perTahap;
    }

    public static class PerTahap {

        @SerializedName("koordinasi_awal")
        private int koordinasiAwal;

        @SerializedName("monitoring_spdp")
        private int monitoringSpdp;

        @SerializedName("penelitian_p24")
        private int penelitianP24;

        @SerializedName("pra_penuntutan_p19")
        private int praPenuntutanP19;

        @SerializedName("tahap_i_p21")
        private int tahapIP21;

        @SerializedName("tahap_ii")
        private int tahapIi;

        public int getKoordinasiAwal() { return koordinasiAwal; }
        public int getMonitoringSpdp() { return monitoringSpdp; }
        public int getPenelitianP24() { return penelitianP24; }
        public int getPraPenuntutanP19() { return praPenuntutanP19; }
        public int getTahapIP21() { return tahapIP21; }
        public int getTahapIi() { return tahapIi; }
    }
}
