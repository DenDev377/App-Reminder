package com.kejaksaan.reminder.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.kejaksaan.reminder.R;
import com.kejaksaan.reminder.model.Berita;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter untuk preview berita horizontal di Dashboard.
 * Mendukung card penutup "Lihat Semua" di posisi akhir saat jumlah berita melebihi batas preview.
 */
public class BeritaDashboardAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_BERITA = 0;
    private static final int VIEW_TYPE_SEE_ALL = 1;

    public interface OnBeritaClickListener {
        void onBeritaClick(Berita berita);
    }

    public interface OnSeeAllClickListener {
        void onSeeAllClick();
    }

    private final Context context;
    private final List<Berita> beritaList = new ArrayList<>();
    private boolean showSeeAllCard = false;
    private int remainingCount = 0;
    private OnBeritaClickListener listener;
    private OnSeeAllClickListener seeAllListener;

    public BeritaDashboardAdapter(Context context) {
        this.context = context;
    }

    public void setOnBeritaClickListener(OnBeritaClickListener listener) {
        this.listener = listener;
    }

    public void setOnSeeAllClickListener(OnSeeAllClickListener seeAllListener) {
        this.seeAllListener = seeAllListener;
    }

    public void setBeritaList(List<Berita> list) {
        setBeritaList(list, false, 0);
    }

    public void setBeritaList(List<Berita> list, boolean showSeeAllCard, int remainingCount) {
        this.beritaList.clear();
        if (list != null) {
            this.beritaList.addAll(list);
        }
        this.showSeeAllCard = showSeeAllCard && !this.beritaList.isEmpty();
        this.remainingCount = Math.max(0, remainingCount);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        if (showSeeAllCard && position == beritaList.size()) {
            return VIEW_TYPE_SEE_ALL;
        }
        return VIEW_TYPE_BERITA;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_SEE_ALL) {
            View view = inflater.inflate(R.layout.item_berita_see_all, parent, false);
            return new SeeAllViewHolder(view);
        }
        View view = inflater.inflate(R.layout.item_berita_horizontal, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof SeeAllViewHolder) {
            ((SeeAllViewHolder) holder).bind(remainingCount, seeAllListener);
        } else if (holder instanceof ViewHolder) {
            Berita berita = beritaList.get(position);
            ((ViewHolder) holder).bind(berita, listener);
        }
    }

    @Override
    public int getItemCount() {
        return beritaList.size() + (showSeeAllCard ? 1 : 0);
    }

    public static class SeeAllViewHolder extends RecyclerView.ViewHolder {

        private final View cardSeeAllBerita;
        private final TextView tvSeeAllSubtitle;

        public SeeAllViewHolder(@NonNull View itemView) {
            super(itemView);
            cardSeeAllBerita = itemView.findViewById(R.id.cardSeeAllBerita);
            tvSeeAllSubtitle = itemView.findViewById(R.id.tvSeeAllSubtitle);
        }

        public void bind(int remainingCount, OnSeeAllClickListener clickListener) {
            if (remainingCount > 0) {
                tvSeeAllSubtitle.setText("+" + remainingCount + " berita lainnya");
            } else {
                tvSeeAllSubtitle.setText("Buka semua berita");
            }

            cardSeeAllBerita.setOnClickListener(v -> {
                if (clickListener != null) {
                    clickListener.onSeeAllClick();
                }
            });
        }
    }

    public class ViewHolder extends RecyclerView.ViewHolder {

        private final View cardBerita;
        private final ImageView ivThumbnail;
        private final TextView tvJudul;
        private final TextView tvTanggal;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardBerita = itemView.findViewById(R.id.cardBerita);
            ivThumbnail = itemView.findViewById(R.id.ivThumbnail);
            tvJudul = itemView.findViewById(R.id.tvJudul);
            tvTanggal = itemView.findViewById(R.id.tvTanggal);
        }

        public void bind(Berita berita, OnBeritaClickListener clickListener) {
            if (berita == null) return;

            tvJudul.setText(berita.getJudul() != null ? berita.getJudul() : "-");
            tvTanggal.setText(berita.getFormattedTanggal());

            String imageUrl = berita.getResolvedImageUrl();
            if (imageUrl != null && !imageUrl.isEmpty()) {
                ivThumbnail.setScaleType(ImageView.ScaleType.FIT_CENTER);
                Glide.with(context)
                        .load(imageUrl)
                        .transition(DrawableTransitionOptions.withCrossFade())
                        .placeholder(R.drawable.lambang_kejaksaan)
                        .error(R.drawable.lambang_kejaksaan)
                        .fitCenter()
                        .into(ivThumbnail);
            } else {
                ivThumbnail.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                ivThumbnail.setImageResource(R.drawable.lambang_kejaksaan);
            }

            cardBerita.setOnClickListener(v -> {
                if (clickListener != null) {
                    clickListener.onBeritaClick(berita);
                }
            });
        }
    }
}
