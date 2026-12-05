package com.kejaksaan.reminder;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.kejaksaan.reminder.util.SessionManager;

import com.google.android.material.button.MaterialButton;
import com.kejaksaan.reminder.model.Perkara;
import com.kejaksaan.reminder.model.PerkaraSummary;
import com.kejaksaan.reminder.viewmodel.PerkaraViewModel;

import java.util.List;

public class PerkaraListActivity extends AppCompatActivity {

    private ImageView btnBack;
    private EditText etSearch;
    private ImageView btnClearSearch;
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvPerkara;
    private ProgressBar progressBar;
    private ProgressBar progressBarBottom;

    private LinearLayout layoutEmptyState;
    private ImageView ivEmptyIcon;
    private TextView tvEmptyState;
    private TextView tvEmptySubMessage;
    private MaterialButton btnResetSearch;

    private LinearLayout layoutErrorState;
    private TextView tvErrorMessage;
    private MaterialButton btnRetry;

    private PerkaraAdapter adapter;
    private PerkaraViewModel perkaraViewModel;

    private boolean isKasiPidum = false;

    // Filter Views & State (Khusus Role Kasi PIDUM)
    private TextView tvHeaderTitle;
    private View layoutKasiPidumFilters;
    private TextView chipFilterSemua;
    private TextView chipFilterTanpaJaksa;
    private TextView chipFilterKoordinasiAwal;
    private TextView chipFilterMonitoringSpdp;
    private TextView chipFilterP24;
    private TextView chipFilterP19;
    private TextView chipFilterP21;
    private TextView chipFilterTahapIi;
    private TextView btnSubFilterUrgensi;
    private TextView btnSubFilterStatus;
    private TextView tvResetSubFilter;

    private String selectedTahap = null;
    private boolean isTanpaJaksaChip = false;
    private String selectedUrgensi = null;
    private String selectedStatusKelompok = null;
    private TextView activeStageChip = null;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Verifikasi sesi pengguna
        SessionManager sessionManager = new SessionManager(this);
        if (!sessionManager.isLoggedIn()) {
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        isKasiPidum = sessionManager.isKasiPidum();

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_perkara_list);

        initViews();
        setupWindowInsets();
        setupRecyclerView();
        setupKasiPidumFilters();
        setupSearch();
        setupSwipeRefresh();
        setupViewModel();

        // Tampilkan animasi mengambang SwipeRefreshLayout saat memuat awal
        if (swipeRefresh != null) {
            swipeRefresh.post(() -> swipeRefresh.setRefreshing(true));
        }

        // Initial load
        perkaraViewModel.loadFirstPage("");
    }

    private void initViews() {
        btnBack           = findViewById(R.id.btnBack);
        etSearch          = findViewById(R.id.etSearch);
        btnClearSearch    = findViewById(R.id.btnClearSearch);
        swipeRefresh      = findViewById(R.id.swipeRefresh);
        rvPerkara         = findViewById(R.id.rvPerkara);
        progressBar       = findViewById(R.id.progressBar);
        progressBarBottom = findViewById(R.id.progressBarBottom);

        layoutEmptyState  = findViewById(R.id.layoutEmptyState);
        ivEmptyIcon       = findViewById(R.id.ivEmptyIcon);
        tvEmptyState      = findViewById(R.id.tvEmptyState);
        tvEmptySubMessage = findViewById(R.id.tvEmptySubMessage);
        btnResetSearch    = findViewById(R.id.btnResetSearch);

        layoutErrorState  = findViewById(R.id.layoutErrorState);
        tvErrorMessage    = findViewById(R.id.tvErrorMessage);
        btnRetry          = findViewById(R.id.btnRetry);

        tvHeaderTitle            = findViewById(R.id.tvHeaderTitle);
        layoutKasiPidumFilters   = findViewById(R.id.layoutKasiPidumFilters);
        chipFilterSemua          = findViewById(R.id.chipFilterSemua);
        chipFilterTanpaJaksa     = findViewById(R.id.chipFilterTanpaJaksa);
        chipFilterKoordinasiAwal = findViewById(R.id.chipFilterKoordinasiAwal);
        chipFilterMonitoringSpdp = findViewById(R.id.chipFilterMonitoringSpdp);
        chipFilterP24            = findViewById(R.id.chipFilterP24);
        chipFilterP19            = findViewById(R.id.chipFilterP19);
        chipFilterP21            = findViewById(R.id.chipFilterP21);
        chipFilterTahapIi        = findViewById(R.id.chipFilterTahapIi);
        btnSubFilterUrgensi      = findViewById(R.id.btnSubFilterUrgensi);
        btnSubFilterStatus       = findViewById(R.id.btnSubFilterStatus);
        tvResetSubFilter         = findViewById(R.id.tvResetSubFilter);

        if (isKasiPidum && tvHeaderTitle != null) {
            tvHeaderTitle.setText("Monitoring Perkara");
        }

        btnBack.setOnClickListener(v -> finish());

        ImageView btnRefresh = findViewById(R.id.btnRefresh);
        if (btnRefresh != null) {
            btnRefresh.setOnClickListener(v -> {
                if (swipeRefresh != null) {
                    swipeRefresh.setRefreshing(true);
                }
                String query = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
                perkaraViewModel.loadFirstPage(query);
            });
        }

        btnRetry.setOnClickListener(v -> {
            if (swipeRefresh != null) {
                swipeRefresh.setRefreshing(true);
            }
            String query = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
            perkaraViewModel.loadFirstPage(query);
        });
        btnResetSearch.setOnClickListener(v -> {
            etSearch.setText("");
            hideKeyboard();
            if (searchRunnable != null) {
                searchHandler.removeCallbacks(searchRunnable);
            }
            if (isKasiPidum) {
                resetAllKasiPidumFilters();
            } else {
                if (swipeRefresh != null) {
                    swipeRefresh.setRefreshing(true);
                }
                perkaraViewModel.loadFirstPage("");
            }
        });
    }

    private void setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.headerLayout), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), systemBars.top, v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });

        ViewCompat.setOnApplyWindowInsetsListener(rvPerkara, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), systemBars.bottom + 16);
            return insets;
        });
    }

    private void setupRecyclerView() {
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        rvPerkara.setLayoutManager(layoutManager);

        adapter = new PerkaraAdapter();
        adapter.setShowJaksaInfo(isKasiPidum);
        adapter.setOnItemClickListener(perkara -> {
            if (perkara != null && perkara.getId() > 0) {
                Intent intent = new Intent(PerkaraListActivity.this, DetailPerkaraActivity.class);
                intent.putExtra(DetailPerkaraActivity.EXTRA_PERKARA_ID, perkara.getId());
                intent.putExtra(DetailPerkaraActivity.EXTRA_NOMOR_PERKARA, perkara.getNomorPerkara());
                startActivity(intent);
            } else {
                Toast.makeText(PerkaraListActivity.this, "Data perkara tidak tersedia", Toast.LENGTH_SHORT).show();
            }
        });
        rvPerkara.setAdapter(adapter);

        // Infinite scroll pagination
        rvPerkara.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                if (dy > 0) {
                    int visibleItemCount = layoutManager.getChildCount();
                    int totalItemCount = layoutManager.getItemCount();
                    int firstVisibleItemPosition = layoutManager.findFirstVisibleItemPosition();

                    if ((visibleItemCount + firstVisibleItemPosition) >= totalItemCount - 2
                            && firstVisibleItemPosition >= 0) {
                        perkaraViewModel.loadNextPage();
                    }
                }
            }
        });
    }

    private void setupSearch() {
        btnClearSearch.setOnClickListener(v -> {
            etSearch.setText("");
            hideKeyboard();
            if (searchRunnable != null) {
                searchHandler.removeCallbacks(searchRunnable);
            }
            perkaraViewModel.loadFirstPage("");
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                boolean hasText = s != null && s.length() > 0;
                btnClearSearch.setVisibility(hasText ? View.VISIBLE : View.GONE);
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }

                String query = (s != null) ? s.toString().trim() : "";
                // Auto-search debounce after 400ms
                searchRunnable = () -> perkaraViewModel.loadFirstPage(query);
                searchHandler.postDelayed(searchRunnable, 400);
            }
        });

        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }
                hideKeyboard();
                String query = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
                perkaraViewModel.loadFirstPage(query);
                return true;
            }
            return false;
        });
    }

    private void setupSwipeRefresh() {
        swipeRefresh.setColorSchemeColors(
                Color.parseColor("#00897B"),
                Color.parseColor("#DC2626"),
                Color.parseColor("#D97706")
        );
        swipeRefresh.setOnRefreshListener(() -> {
            String query = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
            perkaraViewModel.loadFirstPage(query);
        });
    }

    private void setupViewModel() {
        perkaraViewModel = new ViewModelProvider(this).get(PerkaraViewModel.class);

        perkaraViewModel.getPerkarasResult().observe(this, result -> {
            if (result == null) return;

            if (result.isLoading()) {
                if (swipeRefresh != null) {
                    swipeRefresh.setRefreshing(true);
                }
                if (progressBar != null) {
                    progressBar.setVisibility(View.GONE);
                }
                layoutEmptyState.setVisibility(View.GONE);
                layoutErrorState.setVisibility(View.GONE);
            } else {
                if (swipeRefresh != null) {
                    swipeRefresh.setRefreshing(false);
                }
                if (progressBar != null) {
                    progressBar.setVisibility(View.GONE);
                }

                if (result.isSuccess()) {
                    layoutErrorState.setVisibility(View.GONE);
                    List<Perkara> perkarasList = result.getData();

                    if (perkarasList == null || perkarasList.isEmpty()) {
                        adapter.setPerkaras(null);
                        rvPerkara.setVisibility(View.GONE);
                        layoutEmptyState.setVisibility(View.VISIBLE);

                        String currentQuery = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
                        boolean hasFilter = isKasiPidum && hasAnyActiveFilter();
                        if (!currentQuery.isEmpty() || hasFilter) {
                            ivEmptyIcon.setImageResource(R.drawable.ic_search);
                            tvEmptyState.setText("Perkara Tidak Ditemukan");
                            tvEmptySubMessage.setText(!currentQuery.isEmpty()
                                    ? "Tidak ada perkara yang cocok dengan \"" + currentQuery + "\""
                                    : "Tidak ada perkara pada kategori filter yang dipilih.");
                            tvEmptySubMessage.setVisibility(View.VISIBLE);
                            btnResetSearch.setText(hasFilter && currentQuery.isEmpty() ? "Reset Filter" : "Reset Pencarian");
                            btnResetSearch.setVisibility(View.VISIBLE);
                        } else {
                            ivEmptyIcon.setImageResource(R.drawable.ic_perkara);
                            tvEmptyState.setText("Data perkara tidak tersedia");
                            tvEmptySubMessage.setText("Belum ada perkara yang terdaftar di sistem.");
                            tvEmptySubMessage.setVisibility(View.VISIBLE);
                            btnResetSearch.setVisibility(View.GONE);
                        }
                    } else {
                        layoutEmptyState.setVisibility(View.GONE);
                        rvPerkara.setVisibility(View.VISIBLE);
                        adapter.setPerkaras(perkarasList);
                    }
                } else if (result.isError()) {
                    String errorMsg = result.getMessage() != null ? result.getMessage() : "Terjadi kesalahan";

                    // Tangani sesi kedaluwarsa 401
                    if (errorMsg.contains("401") || errorMsg.contains("UNAUTHORIZED")) {
                        com.kejaksaan.reminder.util.SessionManager sessionManager = new com.kejaksaan.reminder.util.SessionManager(this);
                        sessionManager.clearSession();
                        Toast.makeText(this, "Sesi telah berakhir. Silakan login kembali.", Toast.LENGTH_LONG).show();
                        Intent intent = new Intent(this, MainActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                        return;
                    }

                    if (adapter.getItemCount() == 0) {
                        layoutErrorState.setVisibility(View.VISIBLE);
                        tvErrorMessage.setText(errorMsg);
                        rvPerkara.setVisibility(View.GONE);
                        layoutEmptyState.setVisibility(View.GONE);
                    } else {
                        Toast.makeText(this, errorMsg, Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });

        perkaraViewModel.getIsPaginating().observe(this, isPaginating -> {
            if (isPaginating != null) {
                progressBarBottom.setVisibility(isPaginating ? View.VISIBLE : View.GONE);
            }
        });

        perkaraViewModel.getPaginationError().observe(this, errorMsg -> {
            if (errorMsg != null && !errorMsg.isEmpty()) {
                Toast.makeText(this, errorMsg, Toast.LENGTH_SHORT).show();
            }
        });

        perkaraViewModel.getSummaryResult().observe(this, summary -> {
            if (isKasiPidum && summary != null) {
                updateFilterChipCounts(summary);
            }
        });
    }

    // ─── Filter Chips & Sub-Filter (Khusus Monitoring Kasi PIDUM) ────────────────

    private void setupKasiPidumFilters() {
        if (layoutKasiPidumFilters == null) return;
        if (!isKasiPidum) {
            layoutKasiPidumFilters.setVisibility(View.GONE);
            return;
        }

        layoutKasiPidumFilters.setVisibility(View.VISIBLE);
        activeStageChip = chipFilterSemua;

        chipFilterSemua.setOnClickListener(v -> selectStageChip(chipFilterSemua, null, false));
        chipFilterTanpaJaksa.setOnClickListener(v -> selectStageChip(chipFilterTanpaJaksa, null, true));
        chipFilterKoordinasiAwal.setOnClickListener(v -> selectStageChip(chipFilterKoordinasiAwal, "Koordinasi Awal", false));
        chipFilterMonitoringSpdp.setOnClickListener(v -> selectStageChip(chipFilterMonitoringSpdp, "Monitoring Penyidikan", false));
        chipFilterP24.setOnClickListener(v -> selectStageChip(chipFilterP24, "P-24", false));
        chipFilterP19.setOnClickListener(v -> selectStageChip(chipFilterP19, "P-19", false));
        chipFilterP21.setOnClickListener(v -> selectStageChip(chipFilterP21, "P-21", false));
        chipFilterTahapIi.setOnClickListener(v -> selectStageChip(chipFilterTahapIi, "Tahap II", false));

        btnSubFilterUrgensi.setOnClickListener(v -> showUrgensiFilterDialog());
        btnSubFilterStatus.setOnClickListener(v -> showStatusKelompokFilterDialog());
        tvResetSubFilter.setOnClickListener(v -> resetAllKasiPidumFilters());

        updateSubFilterViews();
    }

    private void selectStageChip(TextView chipView, String tahapValue, boolean tanpaJaksa) {
        if (activeStageChip != null) {
            activeStageChip.setBackgroundResource(R.drawable.bg_filter_chip_inactive);
            activeStageChip.setTextColor(Color.parseColor("#64748B"));
        }
        activeStageChip = chipView;
        if (chipView != null) {
            chipView.setBackgroundResource(R.drawable.bg_filter_chip_active);
            chipView.setTextColor(Color.parseColor("#FFFFFF"));
        }

        selectedTahap = tahapValue;
        isTanpaJaksaChip = tanpaJaksa;
        if (tanpaJaksa) {
            // Parameter status_kelompok=tanpa_jaksa tidak dapat digabung dengan status_kelompok aktif/selesai
            selectedStatusKelompok = null;
        }

        updateSubFilterViews();
        triggerFilteredReload();
    }

    private void showUrgensiFilterDialog() {
        final String[] labels = {"Semua Urgensi", "Semua Mendesak", "Overdue", "Jatuh Tempo", "H-3"};
        final String[] values = {null, "semua_mendesak", "Overdue", "Jatuh Tempo", "H-3"};

        new AlertDialog.Builder(this)
                .setTitle("Filter Urgensi SLA")
                .setItems(labels, (dialog, which) -> {
                    selectedUrgensi = values[which];
                    updateSubFilterViews();
                    triggerFilteredReload();
                })
                .show();
    }

    private void showStatusKelompokFilterDialog() {
        final String[] labels = {"Semua Status", "Perkara Aktif (Berjalan)", "Perkara Selesai (Arsip)"};
        final String[] values = {null, "aktif", "selesai"};

        new AlertDialog.Builder(this)
                .setTitle("Filter Kelompok Status")
                .setItems(labels, (dialog, which) -> {
                    selectedStatusKelompok = values[which];
                    // Jika sebelumnya memilih chip "Belum P-16" (status_kelompok=tanpa_jaksa) lalu memilih aktif/selesai,
                    // kembalikan chip utama ke "Semua" agar filter status_kelompok tidak saling bertabrakan.
                    if (selectedStatusKelompok != null && isTanpaJaksaChip) {
                        if (activeStageChip != null) {
                            activeStageChip.setBackgroundResource(R.drawable.bg_filter_chip_inactive);
                            activeStageChip.setTextColor(Color.parseColor("#64748B"));
                        }
                        activeStageChip = chipFilterSemua;
                        chipFilterSemua.setBackgroundResource(R.drawable.bg_filter_chip_active);
                        chipFilterSemua.setTextColor(Color.parseColor("#FFFFFF"));
                        isTanpaJaksaChip = false;
                        selectedTahap = null;
                    }
                    updateSubFilterViews();
                    triggerFilteredReload();
                })
                .show();
    }

    private void resetAllKasiPidumFilters() {
        selectedUrgensi = null;
        selectedStatusKelompok = null;
        selectStageChip(chipFilterSemua, null, false);
    }

    private void updateSubFilterViews() {
        if (btnSubFilterUrgensi != null) {
            if (selectedUrgensi != null) {
                String label = "semua_mendesak".equals(selectedUrgensi) ? "Semua Mendesak" : selectedUrgensi;
                btnSubFilterUrgensi.setText("Urgensi: " + label + " ▾");
                btnSubFilterUrgensi.setBackgroundResource(R.drawable.bg_filter_chip_active);
                btnSubFilterUrgensi.setTextColor(Color.parseColor("#FFFFFF"));
            } else {
                btnSubFilterUrgensi.setText("Urgensi: Semua ▾");
                btnSubFilterUrgensi.setBackgroundResource(R.drawable.bg_filter_chip_inactive);
                btnSubFilterUrgensi.setTextColor(Color.parseColor("#334155"));
            }
        }

        if (btnSubFilterStatus != null) {
            if (selectedStatusKelompok != null) {
                String label = "aktif".equals(selectedStatusKelompok) ? "Aktif" : "Selesai";
                btnSubFilterStatus.setText("Status: " + label + " ▾");
                btnSubFilterStatus.setBackgroundResource(R.drawable.bg_filter_chip_active);
                btnSubFilterStatus.setTextColor(Color.parseColor("#FFFFFF"));
            } else {
                btnSubFilterStatus.setText("Status: Semua ▾");
                btnSubFilterStatus.setBackgroundResource(R.drawable.bg_filter_chip_inactive);
                btnSubFilterStatus.setTextColor(Color.parseColor("#334155"));
            }
        }

        if (tvResetSubFilter != null) {
            tvResetSubFilter.setVisibility(hasAnyActiveFilter() ? View.VISIBLE : View.GONE);
        }
    }

    private boolean hasAnyActiveFilter() {
        return selectedTahap != null || isTanpaJaksaChip || selectedUrgensi != null || selectedStatusKelompok != null;
    }

    private void triggerFilteredReload() {
        if (swipeRefresh != null) {
            swipeRefresh.setRefreshing(true);
        }
        String query = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
        String statusParam = isTanpaJaksaChip ? "tanpa_jaksa" : selectedStatusKelompok;
        perkaraViewModel.loadFirstPage(query, selectedTahap, selectedUrgensi, statusParam);
    }

    private void updateFilterChipCounts(PerkaraSummary summary) {
        if (summary == null) return;
        chipFilterSemua.setText("Semua (" + summary.getTotal() + ")");
        chipFilterTanpaJaksa.setText("Belum P-16 (" + summary.getTanpaJaksa() + ")");

        PerkaraSummary.PerTahap pt = summary.getPerTahap();
        if (pt != null) {
            chipFilterKoordinasiAwal.setText("Koordinasi Awal (" + pt.getKoordinasiAwal() + ")");
            chipFilterMonitoringSpdp.setText("Monitoring SPDP (" + pt.getMonitoringSpdp() + ")");
            chipFilterP24.setText("Penelitian P-24 (" + pt.getPenelitianP24() + ")");
            chipFilterP19.setText("Pra-Penuntutan P-19 (" + pt.getPraPenuntutanP19() + ")");
            chipFilterP21.setText("Tahap I / P-21 (" + pt.getTahapIP21() + ")");
            chipFilterTahapIi.setText("Tahap II (" + pt.getTahapIi() + ")");
        }
    }

    private void hideKeyboard() {
        View view = this.getCurrentFocus();
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (searchRunnable != null) {
            searchHandler.removeCallbacks(searchRunnable);
        }
    }
}
