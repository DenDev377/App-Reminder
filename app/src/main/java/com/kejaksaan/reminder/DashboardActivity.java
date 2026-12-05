package com.kejaksaan.reminder;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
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
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.bumptech.glide.signature.ObjectKey;
import com.kejaksaan.reminder.adapter.BeritaDashboardAdapter;
import com.kejaksaan.reminder.adapter.ReminderAdapter;
import com.kejaksaan.reminder.model.Berita;
import com.kejaksaan.reminder.model.BeritaPagination;
import com.kejaksaan.reminder.model.BeritaResponse;
import com.kejaksaan.reminder.model.Perkara;
import com.kejaksaan.reminder.model.PerkaraResponse;
import com.kejaksaan.reminder.model.PerkaraSummary;
import com.kejaksaan.reminder.model.Reminder;
import com.kejaksaan.reminder.model.User;
import com.kejaksaan.reminder.util.FcmTokenManager;
import com.kejaksaan.reminder.util.NotificationHelper;
import com.kejaksaan.reminder.util.SessionManager;
import com.kejaksaan.reminder.viewmodel.AuthViewModel;
import com.kejaksaan.reminder.viewmodel.BeritaViewModel;
import com.kejaksaan.reminder.viewmodel.PerkaraViewModel;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class DashboardActivity extends AppCompatActivity {

    private TextView tvUserName;
    private TextView tvUserRole;
    private ImageView imgProfileAvatar;
    private RecyclerView rvSlaReminders;
    private View layoutSlaReminders;
    private RecyclerView rvBeritaDashboard;
    private SwipeRefreshLayout swipeRefresh;
    private NestedScrollView nestedScrollView;

    private PerkaraViewModel perkaraViewModel;
    private BeritaViewModel beritaViewModel;
    private ReminderAdapter reminderAdapter;
    private BeritaDashboardAdapter beritaDashboardAdapter;

    private static final int MAX_DASHBOARD_BERITA = 5;
    private static final int DASHBOARD_PERKARA_PER_PAGE = 5;

    private boolean isProfileRefreshing = false;
    private boolean isSlaRefreshing = false;
    private boolean isBeritaRefreshing = false;
    private boolean isMonitoringRefreshing = false;

    // Monitoring Perkara Section (Khusus Kasi PIDUM)
    private View layoutKasiMonitoringSection;
    private EditText etDashPerkaraSearch;
    private ImageView btnDashClearPerkaraSearch;
    private TextView chipDashSemua;
    private TextView chipDashTanpaJaksa;
    private TextView chipDashKoordinasiAwal;
    private TextView chipDashMonitoringSpdp;
    private TextView chipDashP24;
    private TextView chipDashP19;
    private TextView chipDashP21;
    private TextView chipDashTahapIi;
    private TextView btnDashUrgensi;
    private TextView btnDashStatus;
    private TextView tvDashResetFilter;
    private ProgressBar pbDashPerkaraLoading;
    private View cardDashPerkaraEmpty;
    private TextView tvDashPerkaraEmptyMsg;
    private View btnDashPerkaraResetEmpty;
    private View cardDashPerkaraError;
    private TextView tvDashPerkaraErrorMsg;
    private View btnDashPerkaraRetry;
    private RecyclerView rvDashMonitoringPerkara;
    private View scrollDashPagination;
    private LinearLayout layoutDashPagination;

    private PerkaraAdapter dashPerkaraAdapter;
    private int dashPerkaraPage = 1;
    private int dashPerkaraLastPage = 1;
    private int dashServerPerPage = DASHBOARD_PERKARA_PER_PAGE;
    private String dashSelectedTahap = null;
    private boolean dashIsTanpaJaksaChip = false;
    private String dashSelectedUrgensi = null;
    private String dashSelectedStatusKelompok = null;
    private TextView dashActiveStageChip = null;
    private boolean hasLoadedDashMonitoringOnce = false;

    private final Handler dashSearchHandler = new Handler(Looper.getMainLooper());
    private Runnable dashSearchRunnable;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                // Hasil izin POST_NOTIFICATIONS (Android 13+)
            });

    @Override
    protected void onResume() {
        super.onResume();
        SessionManager sessionManager = new SessionManager(this);
        if (!sessionManager.isLoggedIn()) {
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        if (perkaraViewModel != null) {
            perkaraViewModel.loadUserProfile();
        }
        applyRoleBasedMenu();
    }

    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }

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

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_dashboard);

        // Inisialisasi Notification Channel untuk notifikasi pengingat SIPETA
        NotificationHelper.createNotificationChannel(this);

        // Cek dan minta runtime permission POST_NOTIFICATIONS untuk Android 13+
        checkNotificationPermission();

        // Periksa dan tawarkan pembebasan penghemat baterai agar alarm offline tidak dibekukan sistem
        com.kejaksaan.reminder.util.BatteryOptimizationHelper.checkAndPromptBatteryOptimization(this);

        // Pastikan token FCM perangkat terdaftar/disinkronkan dengan backend
        FcmTokenManager.registerCurrentTokenToServer(this, null);

        // Top padding for status bar (applied to profile card to avoid pushing background)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.cardUserProfile), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), systemBars.top + 16, v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });

        // Bottom padding for navigation bar background (so background reaches bottom)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.navBarBackground), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), systemBars.bottom + 12);
            return insets;
        });

        // Initialize Views
        tvUserName = findViewById(R.id.tvUserName);
        tvUserRole = findViewById(R.id.tvUserRole);
        imgProfileAvatar = findViewById(R.id.imgProfileAvatar);
        rvSlaReminders = findViewById(R.id.rvSlaReminders);
        layoutSlaReminders = findViewById(R.id.layoutSlaReminders);
        rvBeritaDashboard = findViewById(R.id.rvBeritaDashboard);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        nestedScrollView = findViewById(R.id.nestedScrollView);

        initKasiMonitoringViews();
        applyRoleBasedMenu();

        // Setup SwipeRefreshLayout
        if (swipeRefresh != null) {
            swipeRefresh.setColorSchemeColors(
                    Color.parseColor("#00897B"),
                    Color.parseColor("#DC2626"),
                    Color.parseColor("#D97706")
            );
            swipeRefresh.setOnRefreshListener(this::refreshDashboardData);
        }




        // Bottom Nav Dashboard item: tap to scroll top & refresh
        View navDashboard = findViewById(R.id.navDashboard);
        if (navDashboard != null) {
            navDashboard.setOnClickListener(v -> {
                if (nestedScrollView != null) {
                    nestedScrollView.smoothScrollTo(0, 0);
                }
                if (swipeRefresh != null) {
                    swipeRefresh.setRefreshing(true);
                }
                refreshDashboardData();
            });
        }

        // Setup RecyclerView SLA Reminders (Horizontal Carousel)
        LinearLayoutManager slaLayoutManager =
                new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false);
        rvSlaReminders.setLayoutManager(slaLayoutManager);
        rvSlaReminders.setNestedScrollingEnabled(false);
        reminderAdapter = new ReminderAdapter(this, true);
        rvSlaReminders.setAdapter(reminderAdapter);

        // Klik item reminder membuka DetailPerkaraActivity atau ReminderListActivity
        reminderAdapter.setOnReminderClickListener(reminder -> {
            if (reminder != null && reminder.getPerkara() != null && reminder.getPerkara().getId() > 0) {
                Intent intent = new Intent(DashboardActivity.this, DetailPerkaraActivity.class);
                intent.putExtra(DetailPerkaraActivity.EXTRA_PERKARA_ID, reminder.getPerkara().getId());
                intent.putExtra(DetailPerkaraActivity.EXTRA_NOMOR_PERKARA, reminder.getPerkara().getNomorPerkara());
                startActivity(intent);
            } else if (reminder != null && reminder.getPerkaraId() > 0) {
                Intent intent = new Intent(DashboardActivity.this, DetailPerkaraActivity.class);
                intent.putExtra(DetailPerkaraActivity.EXTRA_PERKARA_ID, reminder.getPerkaraId());
                startActivity(intent);
            } else {
                Intent intent = new Intent(DashboardActivity.this, ReminderListActivity.class);
                startActivity(intent);
            }
        });

        // Setup RecyclerView Berita Dashboard (Horizontal Carousel)
        if (rvBeritaDashboard != null) {
            LinearLayoutManager beritaLayoutManager =
                    new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false);
            rvBeritaDashboard.setLayoutManager(beritaLayoutManager);
            rvBeritaDashboard.setNestedScrollingEnabled(false);
            beritaDashboardAdapter = new BeritaDashboardAdapter(this);
            rvBeritaDashboard.setAdapter(beritaDashboardAdapter);

            beritaDashboardAdapter.setOnBeritaClickListener(berita -> {
                Intent intent = new Intent(DashboardActivity.this, DetailBeritaActivity.class);
                intent.putExtra(DetailBeritaActivity.EXTRA_BERITA, berita);
                startActivity(intent);
            });

            beritaDashboardAdapter.setOnSeeAllClickListener(() -> {
                Intent intent = new Intent(DashboardActivity.this, BeritaListActivity.class);
                startActivity(intent);
            });
        }

        // Initialize ViewModels
        perkaraViewModel = new ViewModelProvider(this).get(PerkaraViewModel.class);
        beritaViewModel = new ViewModelProvider(this).get(BeritaViewModel.class);

        // Observe profile changes
        perkaraViewModel.getUserProfileResult().observe(this, result -> {
            if (result == null) return;
            if (result.isLoading()) {
                if (swipeRefresh != null) {
                    swipeRefresh.setRefreshing(true);
                }
            } else {
                isProfileRefreshing = false;
                checkStopDashboardRefresh();
                if (result.isSuccess() && result.getData() != null) {
                    bindUserProfile(result.getData());
                } else if (result.isError()) {
                    Toast.makeText(this, result.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });

        // Observe SLA Reminders
        perkaraViewModel.getSlaRemindersResult().observe(this, result -> {
            if (result == null) return;
            if (result.isLoading()) {
                if (swipeRefresh != null) {
                    swipeRefresh.setRefreshing(true);
                }
            } else {
                isSlaRefreshing = false;
                checkStopDashboardRefresh();
                if (result.isSuccess() && result.getData() != null) {
                    if (new SessionManager(DashboardActivity.this).isKasiPidum()) {
                        layoutSlaReminders.setVisibility(View.GONE);
                        rvSlaReminders.setVisibility(View.GONE);
                        return;
                    }
                    List<Reminder> reminders = result.getData();
                    // Selaraskan jadwal alarm offline mandiri (H-3, H-1, H-0) ke sistem Android
                    com.kejaksaan.reminder.util.LocalAlarmScheduler.scheduleAlarmsForReminders(DashboardActivity.this, reminders);

                    if (reminders.isEmpty()) {
                        layoutSlaReminders.setVisibility(View.GONE);
                        rvSlaReminders.setVisibility(View.GONE);
                    } else {
                        layoutSlaReminders.setVisibility(View.VISIBLE);
                        rvSlaReminders.setVisibility(View.VISIBLE);
                        // Prioritaskan P-24 (termasuk yang lewat 7 hari / overdue) dan Overdue di urutan terdepan card
                        List<Reminder> sortedList = new ArrayList<>(reminders);
                        Collections.sort(sortedList, (r1, r2) -> {
                            int p1 = getReminderPriority(r1);
                            int p2 = getReminderPriority(r2);
                            if (p1 != p2) {
                                return Integer.compare(p1, p2);
                            }
                            return Integer.compare(r1.getSisaHari(), r2.getSisaHari());
                        });

                        List<Reminder> displayList = new ArrayList<>();
                        int maxCount = Math.min(10, sortedList.size());
                        for (int i = 0; i < maxCount; i++) {
                            displayList.add(sortedList.get(i));
                        }
                        reminderAdapter.setReminderList(displayList);
                    }
                } else if (result.isError()) {
                    layoutSlaReminders.setVisibility(View.GONE);
                    rvSlaReminders.setVisibility(View.GONE);
                }
            }
        });

        // Observe Dashboard Berita
        beritaViewModel.getDashboardBeritasResult().observe(this, result -> {
            if (result == null) return;
            if (result.isLoading()) {
                if (swipeRefresh != null) {
                    swipeRefresh.setRefreshing(true);
                }
            } else {
                isBeritaRefreshing = false;
                checkStopDashboardRefresh();
                if (result.isSuccess() && result.getData() != null) {
                    BeritaResponse response = result.getData();
                    List<Berita> rawList = response.getData() != null ? response.getData() : new ArrayList<>();
                    int displayCount = Math.min(MAX_DASHBOARD_BERITA, rawList.size());
                    List<Berita> limitedList = new ArrayList<>(rawList.subList(0, displayCount));

                    BeritaPagination pagination = response.getPagination();
                    boolean hasMore;
                    int remainingCount = 0;
                    if (pagination != null) {
                        hasMore = pagination.isHasMore()
                                || pagination.getTotal() > displayCount
                                || rawList.size() > displayCount;
                        if (pagination.getTotal() > displayCount) {
                            remainingCount = pagination.getTotal() - displayCount;
                        } else if (rawList.size() > displayCount) {
                            remainingCount = rawList.size() - displayCount;
                        }
                    } else {
                        hasMore = rawList.size() > displayCount;
                        remainingCount = Math.max(0, rawList.size() - displayCount);
                    }

                    if (beritaDashboardAdapter != null) {
                        beritaDashboardAdapter.setBeritaList(limitedList, hasMore, remainingCount);
                    }
                }
            }
        });

        // Observe Dashboard Monitoring Perkara (Khusus Kasi PIDUM)
        perkaraViewModel.getDashboardPerkarasResult().observe(this, result -> {
            if (result == null) return;
            if (!new SessionManager(DashboardActivity.this).isKasiPidum()) return;

            if (result.isLoading()) {
                if (pbDashPerkaraLoading != null) pbDashPerkaraLoading.setVisibility(View.VISIBLE);
                if (cardDashPerkaraEmpty != null) cardDashPerkaraEmpty.setVisibility(View.GONE);
                if (cardDashPerkaraError != null) cardDashPerkaraError.setVisibility(View.GONE);
            } else {
                isMonitoringRefreshing = false;
                checkStopDashboardRefresh();
                if (pbDashPerkaraLoading != null) pbDashPerkaraLoading.setVisibility(View.GONE);

                if (result.isSuccess() && result.getData() != null) {
                    handleDashboardPerkaraSuccess(result.getData());
                } else if (result.isError()) {
                    if (rvDashMonitoringPerkara != null) rvDashMonitoringPerkara.setVisibility(View.GONE);
                    if (scrollDashPagination != null) scrollDashPagination.setVisibility(View.GONE);
                    if (cardDashPerkaraEmpty != null) cardDashPerkaraEmpty.setVisibility(View.GONE);
                    if (cardDashPerkaraError != null) cardDashPerkaraError.setVisibility(View.VISIBLE);
                    if (tvDashPerkaraErrorMsg != null) {
                        tvDashPerkaraErrorMsg.setText(result.getMessage() != null
                                ? result.getMessage()
                                : "Gagal memuat monitoring perkara.");
                    }
                }
            }
        });

        // Fetch API on start
        if (swipeRefresh != null) {
            swipeRefresh.post(() -> swipeRefresh.setRefreshing(true));
        }
        refreshDashboardData();

        // Setup Logout functionality
        AuthViewModel authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        
        View.OnClickListener logoutListener = v -> {
            v.setEnabled(false);
            Toast.makeText(this, "Keluar dari sesi...", Toast.LENGTH_SHORT).show();
            authViewModel.logout(() -> runOnUiThread(() -> {
                Intent intent = new Intent(DashboardActivity.this, MainActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }));
        };


        findViewById(R.id.cardBtnLogout).setOnClickListener(logoutListener);

        // Menu Perkara
        findViewById(R.id.menuPerkara).setOnClickListener(v -> {
            Intent intent = new Intent(this, PerkaraListActivity.class);
            startActivity(intent);
        });

        // View All SLA Reminders -> Buka ReminderListActivity
        findViewById(R.id.tvViewAllSla).setOnClickListener(v -> {
            Intent intent = new Intent(this, ReminderListActivity.class);
            startActivity(intent);
        });

        // Menu Reminder -> Buka ReminderListActivity
        findViewById(R.id.menuReminder).setOnClickListener(v -> {
            Intent intent = new Intent(this, ReminderListActivity.class);
            startActivity(intent);
        });

        // Menu Timeline (Riwayat Aktivitas Perkara) -> Buka TimelineListActivity
        View menuTimeline = findViewById(R.id.menuTimeline);
        if (menuTimeline != null) {
            menuTimeline.setOnClickListener(v -> {
                Intent intent = new Intent(this, TimelineListActivity.class);
                startActivity(intent);
            });
        }

        // Card User Profile -> Buka ProfileActivity
        findViewById(R.id.cardUserProfile).setOnClickListener(v -> {
            Intent intent = new Intent(this, ProfileActivity.class);
            startActivity(intent);
        });

        // Grid Menu: Profile -> Buka ProfileActivity
        findViewById(R.id.menuProfile).setOnClickListener(v -> {
            Intent intent = new Intent(this, ProfileActivity.class);
            startActivity(intent);
        });

        // Grid Menu: Berita -> Buka BeritaListActivity
        View menuBerita = findViewById(R.id.menuBerita);
        if (menuBerita != null) {
            menuBerita.setOnClickListener(v -> {
                Intent intent = new Intent(this, BeritaListActivity.class);
                startActivity(intent);
            });
        }

        // View All Berita -> Buka BeritaListActivity
        View tvViewAllBerita = findViewById(R.id.tvViewAllBerita);
        if (tvViewAllBerita != null) {
            tvViewAllBerita.setOnClickListener(v -> {
                Intent intent = new Intent(this, BeritaListActivity.class);
                startActivity(intent);
            });
        }

        // Grid Menu: Log SLA (Audit Trail Reminder SLA) -> Buka ReminderLogListActivity
        View menuLogReminder = findViewById(R.id.menuLogReminder);
        if (menuLogReminder != null) {
            menuLogReminder.setOnClickListener(v -> {
                Intent intent = new Intent(this, ReminderLogListActivity.class);
                startActivity(intent);
            });
        }

        // Bottom Navigation Bar - Notifikasi
        View navNotifikasi = findViewById(R.id.navNotifikasi);
        if (navNotifikasi != null) {
            navNotifikasi.setOnClickListener(v -> {
                Intent intent = new Intent(this, NotificationActivity.class);
                startActivity(intent);
                overridePendingTransition(0, 0);
            });
        }

        // Grid Menu Khusus Kasi PIDUM (3 menu utama simetris: Log SLA, Berita, Profil)
        View menuKasiLogSla = findViewById(R.id.menuKasiLogSla);
        if (menuKasiLogSla != null) {
            menuKasiLogSla.setOnClickListener(v -> startActivity(new Intent(this, ReminderLogListActivity.class)));
        }
        View menuKasiBerita = findViewById(R.id.menuKasiBerita);
        if (menuKasiBerita != null) {
            menuKasiBerita.setOnClickListener(v -> startActivity(new Intent(this, BeritaListActivity.class)));
        }
        View menuKasiProfil = findViewById(R.id.menuKasiProfil);
        if (menuKasiProfil != null) {
            menuKasiProfil.setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
        }

        // Section Monitoring Perkara "Lihat Semua" -> Buka halaman penuh PerkaraListActivity
        View tvViewAllMonitoringPerkara = findViewById(R.id.tvViewAllMonitoringPerkara);
        if (tvViewAllMonitoringPerkara != null) {
            tvViewAllMonitoringPerkara.setOnClickListener(v ->
                    startActivity(new Intent(this, PerkaraListActivity.class)));
        }

        // Tangani navigasi jika aplikasi dibuka dari notifikasi FCM
        handlePendingNotificationIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handlePendingNotificationIntent(intent);
    }

    private void handlePendingNotificationIntent(Intent intent) {
        if (intent == null) return;
        String clickAction = intent.getStringExtra("click_action");
        String type = intent.getStringExtra("type");
        String eventType = intent.getStringExtra("event_type");

        int perkaraId = intent.getIntExtra(DetailPerkaraActivity.EXTRA_PERKARA_ID, -1);
        if (perkaraId <= 0 && intent.hasExtra("perkara_id")) {
            try {
                String pStr = intent.getStringExtra("perkara_id");
                if (pStr != null) perkaraId = Integer.parseInt(pStr.trim());
            } catch (Exception ignored) {}
        }
        if (perkaraId > 0 || "OPEN_PERKARA_DETAIL".equalsIgnoreCase(clickAction)) {
            if (perkaraId > 0) {
                Intent detailIntent = new Intent(this, DetailPerkaraActivity.class);
                detailIntent.putExtra(DetailPerkaraActivity.EXTRA_PERKARA_ID, perkaraId);
                String nomorPerkara = intent.getStringExtra(DetailPerkaraActivity.EXTRA_NOMOR_PERKARA);
                if (nomorPerkara == null) nomorPerkara = intent.getStringExtra("nomor_perkara");
                if (nomorPerkara != null) {
                    detailIntent.putExtra(DetailPerkaraActivity.EXTRA_NOMOR_PERKARA, nomorPerkara);
                }
                startActivity(detailIntent);
            }
            return;
        }

        if ("berita".equalsIgnoreCase(type) || "BERITA_PUBLISHED".equalsIgnoreCase(eventType)) {
            startActivity(new Intent(this, BeritaListActivity.class));
        }
    }

    private void refreshDashboardData() {
        isProfileRefreshing = true;
        isBeritaRefreshing = true;
        perkaraViewModel.loadUserProfile();
        beritaViewModel.loadDashboardBeritas(MAX_DASHBOARD_BERITA);
        if (new SessionManager(this).isKasiPidum()) {
            isSlaRefreshing = false;
            isMonitoringRefreshing = true;
            dashPerkaraPage = 1;
            hasLoadedDashMonitoringOnce = true;
            loadDashPerkaraPage(1);
        } else {
            isSlaRefreshing = true;
            isMonitoringRefreshing = false;
            perkaraViewModel.loadSlaReminders("semua_mendesak");
        }
    }

    private void applyRoleBasedMenu() {
        boolean isKasiPidum = new SessionManager(this).isKasiPidum();
        View layoutMenuJaksa = findViewById(R.id.layoutMenuJaksa);
        View layoutMenuKasiPidum = findViewById(R.id.layoutMenuKasiPidum);
        View menuReminder = findViewById(R.id.menuReminder);
        View menuTimeline = findViewById(R.id.menuTimeline);
        View menuLogReminder = findViewById(R.id.menuLogReminder);

        if (isKasiPidum) {
            if (layoutMenuJaksa != null) layoutMenuJaksa.setVisibility(View.GONE);
            if (layoutMenuKasiPidum != null) layoutMenuKasiPidum.setVisibility(View.VISIBLE);
            if (layoutKasiMonitoringSection != null) layoutKasiMonitoringSection.setVisibility(View.VISIBLE);
            if (menuReminder != null) menuReminder.setVisibility(View.GONE);
            if (menuTimeline != null) menuTimeline.setVisibility(View.GONE);
            if (menuLogReminder != null) menuLogReminder.setVisibility(View.GONE);
            if (layoutSlaReminders != null) layoutSlaReminders.setVisibility(View.GONE);
            if (rvSlaReminders != null) rvSlaReminders.setVisibility(View.GONE);
            if (!hasLoadedDashMonitoringOnce && perkaraViewModel != null) {
                hasLoadedDashMonitoringOnce = true;
                dashPerkaraPage = 1;
                loadDashPerkaraPage(1);
            }
        } else {
            if (layoutMenuJaksa != null) layoutMenuJaksa.setVisibility(View.VISIBLE);
            if (layoutMenuKasiPidum != null) layoutMenuKasiPidum.setVisibility(View.GONE);
            if (layoutKasiMonitoringSection != null) layoutKasiMonitoringSection.setVisibility(View.GONE);
            if (menuReminder != null) menuReminder.setVisibility(View.VISIBLE);
            if (menuTimeline != null) menuTimeline.setVisibility(View.VISIBLE);
            if (menuLogReminder != null) menuLogReminder.setVisibility(View.VISIBLE);
        }
    }

    private void checkStopDashboardRefresh() {
        if (!isProfileRefreshing && !isSlaRefreshing && !isBeritaRefreshing && !isMonitoringRefreshing
                && swipeRefresh != null) {
            swipeRefresh.setRefreshing(false);
        }
    }

    private void bindUserProfile(User user) {
        if (user == null) return;
        new SessionManager(this).saveUserInfo(user);
        applyRoleBasedMenu();

        tvUserName.setText(user.getName());
        
        String jabatanOrRole = user.getJabatan() != null && !user.getJabatan().isEmpty() 
            ? user.getJabatan() 
            : user.getRole();
        tvUserRole.setText(jabatanOrRole);

        loadDashboardAvatar(user);
    }

    private void loadDashboardAvatar(User user) {
        if (imgProfileAvatar == null) return;

        SessionManager sm = new SessionManager(this);
        String localPath = sm.fetchLocalAvatarPath();
        File localFile = (localPath != null && !localPath.isEmpty()) ? new File(localPath) : null;
        boolean hasLocal = localFile != null && localFile.exists() && localFile.length() > 0;

        String remoteUrl = (user != null) ? user.getResolvedPhotoUrl() : null;
        if (remoteUrl == null || remoteUrl.trim().isEmpty()) {
            remoteUrl = sm.fetchFotoProfilUrl();
        }

        if (remoteUrl != null && !remoteUrl.trim().isEmpty()) {
            com.bumptech.glide.RequestBuilder<android.graphics.drawable.Drawable> errorBuilder = hasLocal
                    ? Glide.with(this).load(localFile).circleCrop()
                    : Glide.with(this).load(R.drawable.logo_kejaksaan).circleCrop();

            Glide.with(this)
                    .load(remoteUrl)
                    .placeholder(R.drawable.logo_kejaksaan)
                    .error(errorBuilder)
                    .signature(new ObjectKey(System.currentTimeMillis()))
                    .circleCrop()
                    .into(imgProfileAvatar);
        } else if (hasLocal) {
            Glide.with(this)
                    .load(localFile)
                    .signature(new ObjectKey(System.currentTimeMillis()))
                    .circleCrop()
                    .into(imgProfileAvatar);
        } else {
            imgProfileAvatar.setImageResource(R.drawable.logo_kejaksaan);
        }
    }

    private int getReminderPriority(Reminder r) {
        if (r == null) return 99;

        // Tahapan monitoring tanpa deadline (seperti Tahap II) tidak boleh masuk kategori darurat
        if (r.isMonitoringStage() || !r.hasDeadline()) {
            return 7;
        }

        boolean isP24 = isP24Reminder(r);
        int sisa = r.getSisaHari();

        // P-24 yang sudah lewat dari 7 hari (overdue) diprioritaskan paling depan pada card
        if (isP24 && sisa < 0) return 1;
        // Reminder Overdue lainnya
        if (sisa < 0) return 2;
        // P-24 Jatuh Tempo / H-3
        if (isP24 && sisa <= 3) return 3;
        // Jatuh tempo hari ini
        if (sisa == 0) return 4;
        // H-3
        if (sisa <= 3) return 5;
        // Aman / lainnya
        return 6;
    }

    private boolean isP24Reminder(Reminder r) {
        if (r == null) return false;
        String tahap = r.getTahap() != null ? r.getTahap() : "";
        String jenis = r.getJenisReminder() != null ? r.getJenisReminder() : "";
        return tahap.toUpperCase().contains("P-24") || tahap.toUpperCase().contains("P24")
                || jenis.toUpperCase().contains("P-24") || jenis.toUpperCase().contains("P24");
    }

    // ─── Section Monitoring Perkara Dashboard (Khusus Role Kasi PIDUM) ───────────

    private void initKasiMonitoringViews() {
        layoutKasiMonitoringSection = findViewById(R.id.layoutKasiMonitoringSection);
        etDashPerkaraSearch         = findViewById(R.id.etDashPerkaraSearch);
        btnDashClearPerkaraSearch   = findViewById(R.id.btnDashClearPerkaraSearch);
        chipDashSemua               = findViewById(R.id.chipDashSemua);
        chipDashTanpaJaksa          = findViewById(R.id.chipDashTanpaJaksa);
        chipDashKoordinasiAwal      = findViewById(R.id.chipDashKoordinasiAwal);
        chipDashMonitoringSpdp      = findViewById(R.id.chipDashMonitoringSpdp);
        chipDashP24                 = findViewById(R.id.chipDashP24);
        chipDashP19                 = findViewById(R.id.chipDashP19);
        chipDashP21                 = findViewById(R.id.chipDashP21);
        chipDashTahapIi             = findViewById(R.id.chipDashTahapIi);
        btnDashUrgensi              = findViewById(R.id.btnDashUrgensi);
        btnDashStatus               = findViewById(R.id.btnDashStatus);
        tvDashResetFilter           = findViewById(R.id.tvDashResetFilter);
        pbDashPerkaraLoading        = findViewById(R.id.pbDashPerkaraLoading);
        cardDashPerkaraEmpty        = findViewById(R.id.cardDashPerkaraEmpty);
        tvDashPerkaraEmptyMsg       = findViewById(R.id.tvDashPerkaraEmptyMsg);
        btnDashPerkaraResetEmpty    = findViewById(R.id.btnDashPerkaraResetEmpty);
        cardDashPerkaraError        = findViewById(R.id.cardDashPerkaraError);
        tvDashPerkaraErrorMsg       = findViewById(R.id.tvDashPerkaraErrorMsg);
        btnDashPerkaraRetry         = findViewById(R.id.btnDashPerkaraRetry);
        rvDashMonitoringPerkara     = findViewById(R.id.rvDashMonitoringPerkara);
        scrollDashPagination        = findViewById(R.id.scrollDashPagination);
        layoutDashPagination        = findViewById(R.id.layoutDashPagination);

        if (rvDashMonitoringPerkara != null) {
            rvDashMonitoringPerkara.setLayoutManager(new LinearLayoutManager(this));
            rvDashMonitoringPerkara.setNestedScrollingEnabled(false);
            dashPerkaraAdapter = new PerkaraAdapter();
            dashPerkaraAdapter.setShowJaksaInfo(true);
            dashPerkaraAdapter.setUseZeroSideMargin(true);
            dashPerkaraAdapter.setOnItemClickListener(perkara -> {
                if (perkara != null && perkara.getId() > 0) {
                    Intent intent = new Intent(DashboardActivity.this, DetailPerkaraActivity.class);
                    intent.putExtra(DetailPerkaraActivity.EXTRA_PERKARA_ID, perkara.getId());
                    intent.putExtra(DetailPerkaraActivity.EXTRA_NOMOR_PERKARA, perkara.getNomorPerkara());
                    startActivity(intent);
                }
            });
            rvDashMonitoringPerkara.setAdapter(dashPerkaraAdapter);
        }

        dashActiveStageChip = chipDashSemua;

        if (chipDashSemua != null) {
            chipDashSemua.setOnClickListener(v -> selectDashStageChip(chipDashSemua, null, false));
            chipDashTanpaJaksa.setOnClickListener(v -> selectDashStageChip(chipDashTanpaJaksa, null, true));
            chipDashKoordinasiAwal.setOnClickListener(v -> selectDashStageChip(chipDashKoordinasiAwal, "Koordinasi Awal", false));
            chipDashMonitoringSpdp.setOnClickListener(v -> selectDashStageChip(chipDashMonitoringSpdp, "Monitoring Penyidikan", false));
            chipDashP24.setOnClickListener(v -> selectDashStageChip(chipDashP24, "P-24", false));
            chipDashP19.setOnClickListener(v -> selectDashStageChip(chipDashP19, "P-19", false));
            chipDashP21.setOnClickListener(v -> selectDashStageChip(chipDashP21, "P-21", false));
            chipDashTahapIi.setOnClickListener(v -> selectDashStageChip(chipDashTahapIi, "Tahap II", false));
        }

        if (btnDashUrgensi != null) {
            btnDashUrgensi.setOnClickListener(v -> showDashUrgensiDialog());
        }
        if (btnDashStatus != null) {
            btnDashStatus.setOnClickListener(v -> showDashStatusDialog());
        }
        if (tvDashResetFilter != null) {
            tvDashResetFilter.setOnClickListener(v -> resetDashPerkaraFilters());
        }
        if (btnDashPerkaraResetEmpty != null) {
            btnDashPerkaraResetEmpty.setOnClickListener(v -> resetDashPerkaraFilters());
        }
        if (btnDashPerkaraRetry != null) {
            btnDashPerkaraRetry.setOnClickListener(v -> loadDashPerkaraPage(dashPerkaraPage));
        }

        if (btnDashClearPerkaraSearch != null && etDashPerkaraSearch != null) {
            btnDashClearPerkaraSearch.setOnClickListener(v -> {
                etDashPerkaraSearch.setText("");
                hideDashKeyboard();
                if (dashSearchRunnable != null) {
                    dashSearchHandler.removeCallbacks(dashSearchRunnable);
                }
                dashPerkaraPage = 1;
                loadDashPerkaraPage(1);
            });

            etDashPerkaraSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    boolean hasText = s != null && s.length() > 0;
                    btnDashClearPerkaraSearch.setVisibility(hasText ? View.VISIBLE : View.GONE);
                }

                @Override
                public void afterTextChanged(Editable s) {
                    if (dashSearchRunnable != null) {
                        dashSearchHandler.removeCallbacks(dashSearchRunnable);
                    }
                    dashSearchRunnable = () -> {
                        dashPerkaraPage = 1;
                        loadDashPerkaraPage(1);
                    };
                    dashSearchHandler.postDelayed(dashSearchRunnable, 400);
                }
            });

            etDashPerkaraSearch.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    if (dashSearchRunnable != null) {
                        dashSearchHandler.removeCallbacks(dashSearchRunnable);
                    }
                    hideDashKeyboard();
                    dashPerkaraPage = 1;
                    loadDashPerkaraPage(1);
                    return true;
                }
                return false;
            });
        }

        updateDashSubFilterViews();
    }

    private void selectDashStageChip(TextView chipView, String tahapValue, boolean tanpaJaksa) {
        if (dashActiveStageChip != null) {
            dashActiveStageChip.setBackgroundResource(R.drawable.bg_filter_chip_inactive);
            dashActiveStageChip.setTextColor(Color.parseColor("#64748B"));
        }
        dashActiveStageChip = chipView;
        if (chipView != null) {
            chipView.setBackgroundResource(R.drawable.bg_filter_chip_active);
            chipView.setTextColor(Color.parseColor("#FFFFFF"));
        }

        dashSelectedTahap = tahapValue;
        dashIsTanpaJaksaChip = tanpaJaksa;
        if (tanpaJaksa) {
            dashSelectedStatusKelompok = null;
        }

        updateDashSubFilterViews();
        dashPerkaraPage = 1;
        loadDashPerkaraPage(1);
    }

    private void showDashUrgensiDialog() {
        final String[] labels = {"Semua Urgensi", "Semua Mendesak", "Overdue", "Jatuh Tempo", "H-3"};
        final String[] values = {null, "semua_mendesak", "Overdue", "Jatuh Tempo", "H-3"};

        new AlertDialog.Builder(this)
                .setTitle("Filter Urgensi SLA")
                .setItems(labels, (dialog, which) -> {
                    dashSelectedUrgensi = values[which];
                    updateDashSubFilterViews();
                    dashPerkaraPage = 1;
                    loadDashPerkaraPage(1);
                })
                .show();
    }

    private void showDashStatusDialog() {
        final String[] labels = {"Semua Status", "Perkara Aktif (Berjalan)", "Perkara Selesai (Arsip)"};
        final String[] values = {null, "aktif", "selesai"};

        new AlertDialog.Builder(this)
                .setTitle("Filter Kelompok Status")
                .setItems(labels, (dialog, which) -> {
                    dashSelectedStatusKelompok = values[which];
                    if (dashSelectedStatusKelompok != null && dashIsTanpaJaksaChip) {
                        if (dashActiveStageChip != null) {
                            dashActiveStageChip.setBackgroundResource(R.drawable.bg_filter_chip_inactive);
                            dashActiveStageChip.setTextColor(Color.parseColor("#64748B"));
                        }
                        dashActiveStageChip = chipDashSemua;
                        if (chipDashSemua != null) {
                            chipDashSemua.setBackgroundResource(R.drawable.bg_filter_chip_active);
                            chipDashSemua.setTextColor(Color.parseColor("#FFFFFF"));
                        }
                        dashIsTanpaJaksaChip = false;
                        dashSelectedTahap = null;
                    }
                    updateDashSubFilterViews();
                    dashPerkaraPage = 1;
                    loadDashPerkaraPage(1);
                })
                .show();
    }

    private void resetDashPerkaraFilters() {
        if (etDashPerkaraSearch != null && etDashPerkaraSearch.getText() != null
                && etDashPerkaraSearch.getText().length() > 0) {
            if (dashSearchRunnable != null) {
                dashSearchHandler.removeCallbacks(dashSearchRunnable);
            }
            etDashPerkaraSearch.setText("");
        }
        dashSelectedUrgensi = null;
        dashSelectedStatusKelompok = null;
        selectDashStageChip(chipDashSemua, null, false);
    }

    private void updateDashSubFilterViews() {
        if (btnDashUrgensi != null) {
            if (dashSelectedUrgensi != null) {
                String label = "semua_mendesak".equals(dashSelectedUrgensi) ? "Semua Mendesak" : dashSelectedUrgensi;
                btnDashUrgensi.setText("Urgensi: " + label + " ▾");
                btnDashUrgensi.setBackgroundResource(R.drawable.bg_filter_chip_active);
                btnDashUrgensi.setTextColor(Color.parseColor("#FFFFFF"));
            } else {
                btnDashUrgensi.setText("Urgensi: Semua ▾");
                btnDashUrgensi.setBackgroundResource(R.drawable.bg_filter_chip_inactive);
                btnDashUrgensi.setTextColor(Color.parseColor("#334155"));
            }
        }

        if (btnDashStatus != null) {
            if (dashSelectedStatusKelompok != null) {
                String label = "aktif".equals(dashSelectedStatusKelompok) ? "Aktif" : "Selesai";
                btnDashStatus.setText("Status: " + label + " ▾");
                btnDashStatus.setBackgroundResource(R.drawable.bg_filter_chip_active);
                btnDashStatus.setTextColor(Color.parseColor("#FFFFFF"));
            } else {
                btnDashStatus.setText("Status: Semua ▾");
                btnDashStatus.setBackgroundResource(R.drawable.bg_filter_chip_inactive);
                btnDashStatus.setTextColor(Color.parseColor("#334155"));
            }
        }

        if (tvDashResetFilter != null) {
            tvDashResetFilter.setVisibility(hasDashActiveFilter() ? View.VISIBLE : View.GONE);
        }
    }

    private boolean hasDashActiveFilter() {
        String query = (etDashPerkaraSearch != null && etDashPerkaraSearch.getText() != null)
                ? etDashPerkaraSearch.getText().toString().trim() : "";
        return !query.isEmpty() || dashSelectedTahap != null || dashIsTanpaJaksaChip
                || dashSelectedUrgensi != null || dashSelectedStatusKelompok != null;
    }

    private void loadDashPerkaraPage(int targetPage) {
        if (perkaraViewModel == null) return;
        dashPerkaraPage = Math.max(1, targetPage);
        String query = (etDashPerkaraSearch != null && etDashPerkaraSearch.getText() != null)
                ? etDashPerkaraSearch.getText().toString().trim() : "";
        String statusParam = dashIsTanpaJaksaChip ? "tanpa_jaksa" : dashSelectedStatusKelompok;

        int serverPage = (dashServerPerPage > DASHBOARD_PERKARA_PER_PAGE)
                ? (((dashPerkaraPage - 1) * DASHBOARD_PERKARA_PER_PAGE) / dashServerPerPage) + 1
                : dashPerkaraPage;

        perkaraViewModel.loadDashboardPerkaraPage(
                serverPage,
                DASHBOARD_PERKARA_PER_PAGE,
                query,
                dashSelectedTahap,
                dashSelectedUrgensi,
                statusParam
        );
    }

    private void handleDashboardPerkaraSuccess(PerkaraResponse response) {
        if (response.getSummary() != null) {
            updateDashFilterChipCounts(response.getSummary());
        }

        PerkaraResponse.PerkaraPage pageData = response.getData();
        List<Perkara> serverItems = (pageData != null && pageData.getData() != null)
                ? pageData.getData()
                : new ArrayList<>();

        int reportedPerPage = (pageData != null && pageData.getPerPage() > 0)
                ? pageData.getPerPage()
                : serverItems.size();
        if (reportedPerPage > 0) {
            dashServerPerPage = reportedPerPage;
        }

        List<Perkara> displayList;
        if (reportedPerPage > DASHBOARD_PERKARA_PER_PAGE && serverItems.size() > DASHBOARD_PERKARA_PER_PAGE) {
            int totalItems = (pageData != null && pageData.getTotal() > 0)
                    ? pageData.getTotal()
                    : serverItems.size();
            dashPerkaraLastPage = Math.max(1, (int) Math.ceil((double) totalItems / DASHBOARD_PERKARA_PER_PAGE));
            dashPerkaraPage = Math.max(1, Math.min(dashPerkaraPage, dashPerkaraLastPage));

            int offset = ((dashPerkaraPage - 1) * DASHBOARD_PERKARA_PER_PAGE) % reportedPerPage;
            int fromIdx = Math.min(offset, serverItems.size());
            int toIdx = Math.min(fromIdx + DASHBOARD_PERKARA_PER_PAGE, serverItems.size());
            displayList = new ArrayList<>(serverItems.subList(fromIdx, toIdx));
        } else {
            dashPerkaraPage = (pageData != null && pageData.getCurrentPage() > 0)
                    ? pageData.getCurrentPage()
                    : dashPerkaraPage;
            dashPerkaraLastPage = (pageData != null && pageData.getLastPage() > 0)
                    ? pageData.getLastPage()
                    : 1;
            int limit = Math.min(DASHBOARD_PERKARA_PER_PAGE, serverItems.size());
            displayList = new ArrayList<>(serverItems.subList(0, limit));
        }

        if (cardDashPerkaraError != null) cardDashPerkaraError.setVisibility(View.GONE);

        if (displayList.isEmpty()) {
            if (dashPerkaraAdapter != null) dashPerkaraAdapter.setPerkaras(null);
            if (rvDashMonitoringPerkara != null) rvDashMonitoringPerkara.setVisibility(View.GONE);
            if (scrollDashPagination != null) scrollDashPagination.setVisibility(View.GONE);
            if (cardDashPerkaraEmpty != null) cardDashPerkaraEmpty.setVisibility(View.VISIBLE);
            if (tvDashPerkaraEmptyMsg != null) {
                tvDashPerkaraEmptyMsg.setText(hasDashActiveFilter()
                        ? "Tidak ada perkara yang sesuai dengan pencarian atau filter."
                        : "Belum ada data perkara yang tersedia.");
            }
            if (btnDashPerkaraResetEmpty != null) {
                btnDashPerkaraResetEmpty.setVisibility(hasDashActiveFilter() ? View.VISIBLE : View.GONE);
            }
        } else {
            if (cardDashPerkaraEmpty != null) cardDashPerkaraEmpty.setVisibility(View.GONE);
            if (rvDashMonitoringPerkara != null) rvDashMonitoringPerkara.setVisibility(View.VISIBLE);
            if (dashPerkaraAdapter != null) dashPerkaraAdapter.setPerkaras(displayList);
            renderDashPaginationBar(dashPerkaraPage, dashPerkaraLastPage);
        }
    }

    private void updateDashFilterChipCounts(PerkaraSummary summary) {
        if (summary == null || chipDashSemua == null) return;
        chipDashSemua.setText("Semua (" + summary.getTotal() + ")");
        chipDashTanpaJaksa.setText("Belum P-16 (" + summary.getTanpaJaksa() + ")");

        PerkaraSummary.PerTahap pt = summary.getPerTahap();
        if (pt != null) {
            chipDashKoordinasiAwal.setText("Koordinasi Awal (" + pt.getKoordinasiAwal() + ")");
            chipDashMonitoringSpdp.setText("Monitoring SPDP (" + pt.getMonitoringSpdp() + ")");
            chipDashP24.setText("Penelitian P-24 (" + pt.getPenelitianP24() + ")");
            chipDashP19.setText("Pra-Penuntutan P-19 (" + pt.getPraPenuntutanP19() + ")");
            chipDashP21.setText("Tahap I / P-21 (" + pt.getTahapIP21() + ")");
            chipDashTahapIi.setText("Tahap II (" + pt.getTahapIi() + ")");
        }
    }

    private void renderDashPaginationBar(int currentPage, int lastPage) {
        if (scrollDashPagination == null || layoutDashPagination == null) return;
        layoutDashPagination.removeAllViews();

        if (lastPage < 1) {
            scrollDashPagination.setVisibility(View.GONE);
            return;
        }
        scrollDashPagination.setVisibility(View.VISIBLE);

        // Tombol Sebelumnya (<)
        TextView btnPrev = createPaginationButton("<", false, currentPage > 1);
        if (currentPage > 1) {
            btnPrev.setOnClickListener(v -> loadDashPerkaraPage(currentPage - 1));
        }
        layoutDashPagination.addView(btnPrev);

        // Nomor halaman (window rapi maksimal ~5 angka agar ringkas)
        int startPage;
        int endPage;
        if (lastPage <= 5) {
            startPage = 1;
            endPage = lastPage;
        } else {
            startPage = Math.max(1, currentPage - 2);
            endPage = Math.min(lastPage, startPage + 4);
            if (endPage - startPage < 4) {
                startPage = Math.max(1, endPage - 4);
            }
        }

        if (startPage > 1) {
            TextView firstBtn = createPaginationButton("1", currentPage == 1, true);
            firstBtn.setOnClickListener(v -> loadDashPerkaraPage(1));
            layoutDashPagination.addView(firstBtn);
            if (startPage > 2) {
                layoutDashPagination.addView(createEllipsisView());
            }
        }

        for (int p = startPage; p <= endPage; p++) {
            final int pageNum = p;
            TextView pageBtn = createPaginationButton(String.valueOf(pageNum), pageNum == currentPage, true);
            if (pageNum != currentPage) {
                pageBtn.setOnClickListener(v -> loadDashPerkaraPage(pageNum));
            }
            layoutDashPagination.addView(pageBtn);
        }

        if (endPage < lastPage) {
            if (endPage < lastPage - 1) {
                layoutDashPagination.addView(createEllipsisView());
            }
            TextView lastBtn = createPaginationButton(String.valueOf(lastPage), currentPage == lastPage, true);
            lastBtn.setOnClickListener(v -> loadDashPerkaraPage(lastPage));
            layoutDashPagination.addView(lastBtn);
        }

        // Tombol Berikutnya (>)
        TextView btnNext = createPaginationButton(">", false, currentPage < lastPage);
        if (currentPage < lastPage) {
            btnNext.setOnClickListener(v -> loadDashPerkaraPage(currentPage + 1));
        }
        layoutDashPagination.addView(btnNext);
    }

    private TextView createPaginationButton(String label, boolean isActive, boolean isEnabled) {
        int sizePx = dpToPx(34);
        int marginPx = dpToPx(3);
        int padHPx = dpToPx(10);

        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, sizePx);
        lp.setMargins(marginPx, 0, marginPx, 0);
        tv.setLayoutParams(lp);
        tv.setMinWidth(sizePx);
        tv.setPadding(padHPx, 0, padHPx, 0);
        tv.setGravity(Gravity.CENTER);
        tv.setText(label);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(null, Typeface.BOLD);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dpToPx(8));

        if (isActive) {
            bg.setColor(Color.parseColor("#00897B"));
            tv.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dpToPx(1), Color.parseColor("#CBD5E1"));
            tv.setTextColor(Color.parseColor("#334155"));
        }
        tv.setBackground(bg);

        tv.setEnabled(isEnabled);
        tv.setClickable(isEnabled);
        tv.setAlpha(isEnabled ? 1.0f : 0.4f);
        return tv;
    }

    private TextView createEllipsisView() {
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dpToPx(34));
        lp.setMargins(dpToPx(2), 0, dpToPx(2), 0);
        tv.setLayoutParams(lp);
        tv.setGravity(Gravity.CENTER);
        tv.setText("...");
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTextColor(Color.parseColor("#64748B"));
        return tv;
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    private void hideDashKeyboard() {
        View view = getCurrentFocus();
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
        if (dashSearchRunnable != null) {
            dashSearchHandler.removeCallbacks(dashSearchRunnable);
        }
    }
}