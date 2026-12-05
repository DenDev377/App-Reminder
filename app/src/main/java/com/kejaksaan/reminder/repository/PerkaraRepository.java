package com.kejaksaan.reminder.repository;

import android.content.Context;

import androidx.lifecycle.MutableLiveData;

import com.kejaksaan.reminder.api.ApiService;
import com.kejaksaan.reminder.api.RetrofitClient;
import com.kejaksaan.reminder.model.Perkara;
import com.kejaksaan.reminder.model.PerkaraResponse;
import com.kejaksaan.reminder.model.User;
import com.kejaksaan.reminder.model.UserResponse;
import com.kejaksaan.reminder.util.ApiResult;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * PerkaraRepository — mengelola pengambilan data kasus (perkara)
 * dan profil pengguna dari API.
 *
 * Pola pemakaian (di ViewModel):
 *   PerkaraRepository repo = new PerkaraRepository(context);
 *   repo.getPerkaras(1, liveData);
 */
public class PerkaraRepository {

    private final ApiService apiService;

    public PerkaraRepository(Context context) {
        this.apiService = RetrofitClient.getApiService(context);
    }

    // ─── Daftar Perkara ──────────────────────────────────────────────────────────

    /**
     * Mengambil daftar perkara dengan query search dan paginasi penuh.
     *
     * @param page    Halaman yang diminta (mulai dari 1)
     * @param search  Kata kunci pencarian (bisa null / kosong)
     * @param result  LiveData yang akan menerima ApiResult<PerkaraResponse.PerkaraPage>
     */
    public void getPerkaras(int page, String search, MutableLiveData<ApiResult<PerkaraResponse.PerkaraPage>> result) {
        result.postValue(ApiResult.loading());

        String query = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
        apiService.getPerkaras(page, query).enqueue(new Callback<PerkaraResponse>() {
            @Override
            public void onResponse(Call<PerkaraResponse> call, Response<PerkaraResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    PerkaraResponse body = response.body();
                    if (body.isSuccess() && body.getData() != null) {
                        result.postValue(ApiResult.success(body.getData()));
                    } else {
                        result.postValue(ApiResult.error("Data perkara kosong atau tidak tersedia"));
                    }
                } else if (response.code() == 401) {
                    result.postValue(ApiResult.error("UNAUTHORIZED:401:Sesi telah berakhir. Silakan login kembali."));
                } else {
                    result.postValue(ApiResult.error(
                            com.kejaksaan.reminder.util.ErrorMessageHelper.parseResponseError(response, "Gagal memuat perkara")
                    ));
                }
            }

            @Override
            public void onFailure(Call<PerkaraResponse> call, Throwable t) {
                result.postValue(ApiResult.error(
                        com.kejaksaan.reminder.util.ErrorMessageHelper.parseThrowable(t)
                ));
            }
        });
    }

    /**
     * Mengambil daftar perkara dengan dukungan filter server-side (tahap, urgensi, status_kelompok)
     * beserta objek summary untuk chip angka pada Mode Monitoring Kasi PIDUM.
     */
    public void getPerkarasFiltered(int page, String search, String tahap, String urgensi,
                                    String statusKelompok, MutableLiveData<ApiResult<PerkaraResponse>> result) {
        getPerkarasFiltered(page, null, search, tahap, urgensi, statusKelompok, result);
    }

    /**
     * Overload dengan dukungan parameter per_page opsional (misal per_page=3 untuk Dashboard Kasi PIDUM).
     */
    public void getPerkarasFiltered(int page, Integer perPage, String search, String tahap, String urgensi,
                                    String statusKelompok, MutableLiveData<ApiResult<PerkaraResponse>> result) {
        result.postValue(ApiResult.loading());

        String query = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
        String tahapParam = (tahap != null && !tahap.trim().isEmpty()) ? tahap.trim() : null;
        String urgensiParam = (urgensi != null && !urgensi.trim().isEmpty()) ? urgensi.trim() : null;
        String statusParam = (statusKelompok != null && !statusKelompok.trim().isEmpty()) ? statusKelompok.trim() : null;
        Integer perPageParam = (perPage != null && perPage > 0) ? perPage : null;

        apiService.getPerkarasFiltered(page, perPageParam, query, tahapParam, urgensiParam, statusParam)
                .enqueue(new Callback<PerkaraResponse>() {
                    @Override
                    public void onResponse(Call<PerkaraResponse> call, Response<PerkaraResponse> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            PerkaraResponse body = response.body();
                            if (body.isSuccess() && body.getData() != null) {
                                result.postValue(ApiResult.success(body));
                            } else {
                                result.postValue(ApiResult.error("Data perkara kosong atau tidak tersedia"));
                            }
                        } else if (response.code() == 401) {
                            result.postValue(ApiResult.error("UNAUTHORIZED:401:Sesi telah berakhir. Silakan login kembali."));
                        } else {
                            result.postValue(ApiResult.error(
                                    com.kejaksaan.reminder.util.ErrorMessageHelper.parseResponseError(response, "Gagal memuat perkara")
                            ));
                        }
                    }

                    @Override
                    public void onFailure(Call<PerkaraResponse> call, Throwable t) {
                        result.postValue(ApiResult.error(
                                com.kejaksaan.reminder.util.ErrorMessageHelper.parseThrowable(t)
                        ));
                    }
                });
    }

    /**
     * Mengambil daftar perkara (paginated).
     *
     * @param page    Halaman yang diminta (mulai dari 1)
     * @param result  LiveData yang akan menerima ApiResult<List<Perkara>>
     */
    public void getPerkaras(int page, MutableLiveData<ApiResult<List<Perkara>>> result) {
        result.postValue(ApiResult.loading());

        apiService.getPerkaras(page).enqueue(new Callback<PerkaraResponse>() {
            @Override
            public void onResponse(Call<PerkaraResponse> call, Response<PerkaraResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    PerkaraResponse body = response.body();

                    if (body.isSuccess() && body.getPerkaraList() != null) {
                        result.postValue(ApiResult.success(body.getPerkaraList()));
                    } else {
                        result.postValue(ApiResult.error("Data perkara kosong atau tidak tersedia"));
                    }
                } else {
                    result.postValue(ApiResult.error(
                            com.kejaksaan.reminder.util.ErrorMessageHelper.parseResponseError(response, "Gagal memuat perkara")
                    ));
                }
            }

            @Override
            public void onFailure(Call<PerkaraResponse> call, Throwable t) {
                result.postValue(ApiResult.error(
                        com.kejaksaan.reminder.util.ErrorMessageHelper.parseThrowable(t)
                ));
            }
        });
    }

    /**
     * Overload: ambil halaman pertama langsung.
     */
    public void getPerkaras(MutableLiveData<ApiResult<List<Perkara>>> result) {
        getPerkaras(1, result);
    }

    // ─── Profil Pengguna ─────────────────────────────────────────────────────────

    /**
     * Mengambil profil user yang sedang login via GET /api/user.
     *
     * @param result  LiveData yang akan menerima ApiResult<User>
     */
    public void getUserProfile(MutableLiveData<ApiResult<User>> result) {
        result.postValue(ApiResult.loading());

        apiService.getUserProfile().enqueue(new Callback<UserResponse>() {
            @Override
            public void onResponse(Call<UserResponse> call, Response<UserResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    UserResponse body = response.body();

                    if (body.isSuccess() && body.getUser() != null) {
                        result.postValue(ApiResult.success(body.getUser()));
                    } else {
                        result.postValue(ApiResult.error("Profil tidak ditemukan"));
                    }
                } else {
                    result.postValue(ApiResult.error(
                            com.kejaksaan.reminder.util.ErrorMessageHelper.parseResponseError(response, "Gagal memuat profil")
                    ));
                }
            }

            @Override
            public void onFailure(Call<UserResponse> call, Throwable t) {
                result.postValue(ApiResult.error(
                        com.kejaksaan.reminder.util.ErrorMessageHelper.parseThrowable(t)
                ));
            }
        });
    }

    // ─── SLA Reminders ───────────────────────────────────────────────────────────

    public void getSlaReminders(String urgensi, MutableLiveData<ApiResult<List<com.kejaksaan.reminder.model.Reminder>>> result) {
        result.postValue(ApiResult.loading());

        apiService.getReminders(urgensi).enqueue(new Callback<com.kejaksaan.reminder.model.ReminderResponse>() {
            @Override
            public void onResponse(Call<com.kejaksaan.reminder.model.ReminderResponse> call, Response<com.kejaksaan.reminder.model.ReminderResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    com.kejaksaan.reminder.model.ReminderResponse body = response.body();
                    
                    if (body.isSuccess() && body.getData() != null && body.getData().getData() != null) {
                        List<com.kejaksaan.reminder.model.Reminder> reminders = new java.util.ArrayList<>(body.getData().getData());
                        
                        // Cek apakah ada perkara Tahap II yang perlu disertakan
                        apiService.getPerkaras(1, "").enqueue(new Callback<com.kejaksaan.reminder.model.PerkaraResponse>() {
                            @Override
                            public void onResponse(Call<com.kejaksaan.reminder.model.PerkaraResponse> callP, Response<com.kejaksaan.reminder.model.PerkaraResponse> respP) {
                                if (respP.isSuccessful() && respP.body() != null && respP.body().getData() != null && respP.body().getData().getData() != null) {
                                    java.util.Set<Integer> existingPerkaraIds = new java.util.HashSet<>();
                                    for (com.kejaksaan.reminder.model.Reminder r : reminders) {
                                        if (r != null) existingPerkaraIds.add(r.getPerkaraId());
                                    }
                                    for (com.kejaksaan.reminder.model.Perkara p : respP.body().getData().getData()) {
                                        if (p != null && !existingPerkaraIds.contains(p.getId()) && com.kejaksaan.reminder.model.Reminder.isTahap2Active(p)) {
                                            com.kejaksaan.reminder.model.Reminder rTahap2 = com.kejaksaan.reminder.model.Reminder.fromPerkaraTahap2(p);
                                            if (rTahap2 != null) reminders.add(rTahap2);
                                        }
                                    }
                                }
                                result.postValue(ApiResult.success(reminders));
                            }

                            @Override
                            public void onFailure(Call<com.kejaksaan.reminder.model.PerkaraResponse> callP, Throwable tP) {
                                result.postValue(ApiResult.success(reminders));
                            }
                        });
                    } else {
                        result.postValue(ApiResult.error("Data reminder kosong"));
                    }
                } else {
                    result.postValue(ApiResult.error(com.kejaksaan.reminder.util.ErrorMessageHelper.parseResponseError(response, "Gagal memuat reminder")));
                }
            }

            @Override
            public void onFailure(Call<com.kejaksaan.reminder.model.ReminderResponse> call, Throwable t) {
                result.postValue(ApiResult.error(com.kejaksaan.reminder.util.ErrorMessageHelper.parseThrowable(t)));
            }
        });
    }
}
