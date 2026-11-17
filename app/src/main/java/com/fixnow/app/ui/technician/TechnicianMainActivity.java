package com.fixnow.app.ui.technician;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fixnow.app.data.model.NguoiDung;
import com.fixnow.app.data.model.YeuCauSuaChua;
import com.fixnow.app.data.repository.AuthRepository;
import com.fixnow.app.data.repository.GeoTechnicianRepository;
import com.fixnow.app.databinding.ActivityTechnicianMainBinding;
import com.fixnow.app.utils.Constants;
import com.fixnow.app.utils.LocationHelper;
import com.fixnow.app.utils.OsmMapHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TechnicianMainActivity extends AppCompatActivity {

    private ActivityTechnicianMainBinding binding;
    private GeoTechnicianRepository geoRepo;
    private AuthRepository authRepo;

    private NearbyJobAdapter adapter;
    private double currentLat = LocationHelper.DEFAULT_LAT;
    private double currentLng = LocationHelper.DEFAULT_LNG;

    private NguoiDung currentTech;
    private com.google.firebase.firestore.ListenerRegistration activeJobListener;
    private YeuCauSuaChua currentActiveJob;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTechnicianMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        geoRepo = GeoTechnicianRepository.getInstance();
        authRepo = AuthRepository.getInstance();

        setupUI();
        initLocationAndMap();
        loadTechnicianProfile();
    }

    private void setupUI() {
        adapter = new NearbyJobAdapter(currentLat, currentLng, (job, distanceKm) -> {
            Intent intent = new Intent(TechnicianMainActivity.this, JobDetailQuoteActivity.class);
            intent.putExtra("job", job);
            intent.putExtra("distanceKm", distanceKm);
            startActivity(intent);
        });

        binding.rvNearbyJobs.setLayoutManager(new LinearLayoutManager(this));
        binding.rvNearbyJobs.setAdapter(adapter);

        binding.switchOnline.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (currentTech != null) {
                geoRepo.updateTechnicianOnlineStatus(currentTech.getUid(), isChecked, currentLat, currentLng, new GeoTechnicianRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        Toast.makeText(TechnicianMainActivity.this, isChecked ? "Đang trực tuyến" : "Đã tắt trực tuyến", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(Exception exception) {
                        Toast.makeText(TechnicianMainActivity.this, "Cập nhật trạng thái thất bại", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void initLocationAndMap() {
        OsmMapHelper.setupMapView(binding.mapViewTechnician, currentLat, currentLng, 14.5);
        OsmMapHelper.addRadiusCircle(binding.mapViewTechnician, currentLat, currentLng, Constants.DEFAULT_SEARCH_RADIUS_KM * 1000.0);
        OsmMapHelper.addMarker(binding.mapViewTechnician, currentLat, currentLng, "Vị trí của bạn", "Đang trực tuyến");

        // Lấy tọa độ GPS (hoặc tọa độ dự phòng nếu bị từ chối quyền - Review Focus #2)
        LocationHelper.getCurrentLocation(this, (latitude, longitude, isFallback) -> {
            this.currentLat = latitude;
            this.currentLng = longitude;
            OsmMapHelper.clearOverlays(binding.mapViewTechnician);
            OsmMapHelper.setupMapView(binding.mapViewTechnician, currentLat, currentLng, 14.5);
            OsmMapHelper.addRadiusCircle(binding.mapViewTechnician, currentLat, currentLng, Constants.DEFAULT_SEARCH_RADIUS_KM * 1000.0);
            OsmMapHelper.addMarker(binding.mapViewTechnician, currentLat, currentLng, "Vị trí của bạn", "Đang trực tuyến");
            scanNearbyJobs();
        });
    }

    private void loadTechnicianProfile() {
        authRepo.getCurrentUserProfile(new AuthRepository.Callback<NguoiDung>() {
            @Override
            public void onSuccess(NguoiDung user) {
                currentTech = user;
                binding.tvTechName.setText(user.getHoTen() != null ? user.getHoTen() : "Thợ Sửa Chữa");
                String stats = (user.getDiemDanhGia() > 0 ? user.getDiemDanhGia() : 5.0) + " ★ | " +
                        user.getSoDonHoanThanh() + " đơn hoàn thành";
                binding.tvTechStats.setText(stats);
                binding.switchOnline.setChecked(user.isTrangThaiTrucTuyen());
                listenToActiveAssignedJob();
                scanNearbyJobs();
            }

            @Override
            public void onError(Exception exception) {
                scanNearbyJobs();
            }
        });
    }

    private void scanNearbyJobs() {
        binding.progressRadar.setVisibility(View.VISIBLE);
        List<String> skills = currentTech != null ? currentTech.getKyNang() : Collections.emptyList();

        geoRepo.getNearbyRequests(currentLat, currentLng, skills, new GeoTechnicianRepository.Callback<List<YeuCauSuaChua>>() {
            @Override
            public void onSuccess(List<YeuCauSuaChua> jobs) {
                binding.progressRadar.setVisibility(View.GONE);
                if (jobs.isEmpty()) {
                    binding.tvNoJobs.setVisibility(View.VISIBLE);
                    binding.rvNearbyJobs.setVisibility(View.GONE);
                    binding.tvRadarStatus.setText("Radar 5km: Không có đơn mới quanh khu vực");
                } else {
                    binding.tvNoJobs.setVisibility(View.GONE);
                    binding.rvNearbyJobs.setVisibility(View.VISIBLE);
                    binding.tvRadarStatus.setText("Radar 5km: Phát hiện " + jobs.size() + " yêu cầu sửa chữa");
                    adapter.updateJobs(jobs, currentLat, currentLng);

                    // Thêm markers cho các đơn hàng
                    for (YeuCauSuaChua j : jobs) {
                        if (j.getViDo() != 0 && j.getKinhDo() != 0) {
                            OsmMapHelper.addMarker(
                                    binding.mapViewTechnician,
                                    j.getViDo(),
                                    j.getKinhDo(),
                                    "[" + j.getChuyenMon() + "] " + (j.getDiaChiText() != null ? j.getDiaChiText() : ""),
                                    j.getMoTaSuCo()
                            );
                        }
                    }
                }
            }

            @Override
            public void onError(Exception exception) {
                binding.progressRadar.setVisibility(View.GONE);
                binding.tvRadarStatus.setText("Lỗi quét radar: " + exception.getMessage());
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding.mapViewTechnician != null) {
            binding.mapViewTechnician.onResume();
        }
        scanNearbyJobs();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (binding.mapViewTechnician != null) {
            binding.mapViewTechnician.onPause();
        }
    }

    private void listenToActiveAssignedJob() {
        if (currentTech == null || currentTech.getUid() == null) return;
        activeJobListener = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection(Constants.COLLECTION_YEU_CAU)
                .whereEqualTo("maThoDuocChon", currentTech.getUid())
                .whereIn("trangThai", java.util.Arrays.asList(Constants.STATUS_DA_CHOT, Constants.STATUS_DANG_SUA))
                .limit(1)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || isFinishing() || isDestroyed()) return;
                    if (snapshots != null && !snapshots.isEmpty()) {
                        YeuCauSuaChua job = snapshots.getDocuments().get(0).toObject(YeuCauSuaChua.class);
                        if (job != null) {
                            currentActiveJob = job;
                            binding.cardActiveJob.setVisibility(View.VISIBLE);
                            binding.tvActiveJobDesc.setText("Đơn #" + job.getMaYeuCau() + ": " +
                                    (job.getTenKhachHang() != null ? job.getTenKhachHang() : "Khách hàng") +
                                    " (" + (job.getDiaChiText() != null ? job.getDiaChiText() : "") + ")");
                            binding.btnViewActiveJob.setOnClickListener(v -> {
                                Intent intent = new Intent(TechnicianMainActivity.this, ActiveJobProgressActivity.class);
                                intent.putExtra(ActiveJobProgressActivity.EXTRA_JOB, currentActiveJob);
                                startActivity(intent);
                            });
                            return;
                        }
                    }
                    binding.cardActiveJob.setVisibility(View.GONE);
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (activeJobListener != null) {
            activeJobListener.remove();
        }
    }
}
