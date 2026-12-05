package com.kejaksaan.reminder.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import androidx.lifecycle.Observer;

import com.kejaksaan.reminder.model.Perkara;
import com.kejaksaan.reminder.model.PerkaraResponse;
import com.kejaksaan.reminder.model.PerkaraSummary;
import com.kejaksaan.reminder.model.User;
import com.kejaksaan.reminder.repository.PerkaraRepository;
import com.kejaksaan.reminder.util.ApiResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * PerkaraViewModel — ViewModel untuk layar Daftar Perkara & Profil.
 */
public class PerkaraViewModel extends AndroidViewModel {

    private final PerkaraRepository perkaraRepository;

    private final MutableLiveData<ApiResult<List<Perkara>>> perkarasResult = new MutableLiveData<>();
    private final MutableLiveData<PerkaraSummary> summaryResult = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isPaginating = new MutableLiveData<>(false);
    private final MutableLiveData<String> paginationError = new MutableLiveData<>();

    private final MutableLiveData<ApiResult<User>>          userProfileResult = new MutableLiveData<>();
    private final MutableLiveData<ApiResult<List<com.kejaksaan.reminder.model.Reminder>>> slaRemindersResult = new MutableLiveData<>();
    private final MutableLiveData<ApiResult<PerkaraResponse>> dashboardPerkarasResult = new MutableLiveData<>();

    private final List<Perkara> accumulatedPerkaras = new ArrayList<>();
    private final Set<Integer> existingPerkaraIds = new HashSet<>();

    private String searchKeyword = "";
    private String filterTahap = null;
    private String filterUrgensi = null;
    private String filterStatusKelompok = null;
    private int currentPage = 1;
    private int lastPage = 1;
    private boolean isLoading = false;
    private boolean isLastPage = false;

    public PerkaraViewModel(@NonNull Application application) {
        super(application);
        perkaraRepository = new PerkaraRepository(application);
    }

    // ─── Exposed LiveData ────────────────────────────────────────────────────────

    public LiveData<ApiResult<List<Perkara>>> getPerkarasResult() {
        return perkarasResult;
    }

    public LiveData<PerkaraSummary> getSummaryResult() {
        return summaryResult;
    }

    public LiveData<Boolean> getIsPaginating() {
        return isPaginating;
    }

    public LiveData<String> getPaginationError() {
        return paginationError;
    }

    public LiveData<ApiResult<User>> getUserProfileResult() {
        return userProfileResult;
    }

    public LiveData<ApiResult<List<com.kejaksaan.reminder.model.Reminder>>> getSlaRemindersResult() {
        return slaRemindersResult;
    }

    public LiveData<ApiResult<PerkaraResponse>> getDashboardPerkarasResult() {
        return dashboardPerkarasResult;
    }

    /**
     * Memuat halaman tertentu untuk section Monitoring Perkara di Dashboard Kasi PIDUM (paginasi tombol nomor halaman).
     */
    public void loadDashboardPerkaraPage(int page, int perPage, String search, String tahap,
                                         String urgensi, String statusKelompok) {
        perkaraRepository.getPerkarasFiltered(
                Math.max(1, page),
                perPage > 0 ? perPage : null,
                search,
                tahap,
                urgensi,
                statusKelompok,
                dashboardPerkarasResult
        );
    }

    public boolean isLoading() {
        return isLoading;
    }

    public boolean isLastPage() {
        return isLastPage;
    }

    public String getSearchKeyword() {
        return searchKeyword;
    }

    // ─── Perkara List & Search Methods ───────────────────────────────────────────

    /**
     * Memuat halaman pertama daftar perkara dengan opsi kata kunci pencarian.
     *
     * @param search Kata kunci pencarian nomor perkara, nama tersangka, dll.
     */
    public void loadFirstPage(String search) {
        this.searchKeyword = search != null ? search.trim() : "";
        this.currentPage = 1;
        this.lastPage = 1;
        this.isLastPage = false;
        this.isLoading = true;

        this.accumulatedPerkaras.clear();
        this.existingPerkaraIds.clear();

        perkarasResult.setValue(ApiResult.loading());

        fetchPage(1, false);
    }

    /**
     * Memuat halaman pertama daftar perkara dengan kombinasi kata kunci dan filter server-side.
     */
    public void loadFirstPage(String search, String tahap, String urgensi, String statusKelompok) {
        this.filterTahap = (tahap != null && !tahap.trim().isEmpty()) ? tahap.trim() : null;
        this.filterUrgensi = (urgensi != null && !urgensi.trim().isEmpty()) ? urgensi.trim() : null;
        this.filterStatusKelompok = (statusKelompok != null && !statusKelompok.trim().isEmpty()) ? statusKelompok.trim() : null;
        loadFirstPage(search);
    }

    /**
     * Overload: muat daftar perkara tanpa kata kunci.
     */
    public void loadPerkaras() {
        loadFirstPage("");
    }

    /**
     * Overload: muat daftar perkara dengan kata kunci.
     */
    public void loadPerkaras(String search) {
        loadFirstPage(search);
    }

    /**
     * Memuat halaman berikutnya saat scroll mencapai batas bawah.
     */
    public void loadNextPage() {
        if (isLoading || isLastPage) {
            return;
        }

        int nextPage = currentPage + 1;
        if (nextPage > lastPage) {
            isLastPage = true;
            return;
        }

        this.isLoading = true;
        isPaginating.setValue(true);

        fetchPage(nextPage, true);
    }

    /**
     * Refresh halaman saat ini sesuai keyword pencarian yang aktif.
     */
    public void refresh() {
        loadFirstPage(searchKeyword);
    }

    private void fetchPage(int pageToFetch, boolean isPaginationCall) {
        MutableLiveData<ApiResult<PerkaraResponse>> pageResult = new MutableLiveData<>();
        Observer<ApiResult<PerkaraResponse>> observer = new Observer<ApiResult<PerkaraResponse>>() {
            @Override
            public void onChanged(ApiResult<PerkaraResponse> result) {
                if (result == null || result.isLoading()) {
                    return;
                }
                pageResult.removeObserver(this);

                isLoading = false;
                if (isPaginationCall) {
                    isPaginating.setValue(false);
                }

                if (result.isSuccess() && result.getData() != null) {
                    PerkaraResponse response = result.getData();
                    if (response.getSummary() != null) {
                        summaryResult.setValue(response.getSummary());
                    }

                    PerkaraResponse.PerkaraPage data = response.getData();
                    if (data != null) {
                        currentPage = data.getCurrentPage() > 0 ? data.getCurrentPage() : pageToFetch;
                        lastPage = data.getLastPage() > 0 ? data.getLastPage() : 1;
                        isLastPage = currentPage >= lastPage;

                        List<Perkara> newItems = data.getData();
                        if (newItems != null && !newItems.isEmpty()) {
                            for (Perkara item : newItems) {
                                if (item != null && !existingPerkaraIds.contains(item.getId())) {
                                    existingPerkaraIds.add(item.getId());
                                    accumulatedPerkaras.add(item);
                                }
                            }
                        } else {
                            isLastPage = true;
                        }
                    } else {
                        isLastPage = true;
                    }

                    perkarasResult.setValue(ApiResult.success(new ArrayList<>(accumulatedPerkaras)));
                } else if (result.isError()) {
                    String errorMsg = result.getMessage() != null ? result.getMessage() : "Gagal memuat data perkara";
                    if (isPaginationCall) {
                        paginationError.setValue(errorMsg);
                    } else {
                        perkarasResult.setValue(ApiResult.error(errorMsg));
                    }
                }
            }
        };
        pageResult.observeForever(observer);

        perkaraRepository.getPerkarasFiltered(pageToFetch, searchKeyword, filterTahap, filterUrgensi, filterStatusKelompok, pageResult);
    }

    // ─── Profil & Reminders ──────────────────────────────────────────────────────

    /**
     * Muat profil user yang sedang login.
     */
    public void loadUserProfile() {
        perkaraRepository.getUserProfile(userProfileResult);
    }

    /**
     * Muat SLA Reminders
     */
    public void loadSlaReminders(String urgensi) {
        perkaraRepository.getSlaReminders(urgensi, slaRemindersResult);
    }

    /**
     * Getter halaman saat ini (untuk keperluan UI pagination).
     */
    public int getCurrentPage() {
        return currentPage;
    }
}
