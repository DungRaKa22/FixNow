package com.fixnow.app.utils;

public final class Constants {

    private Constants() {
        // Prevent instantiation
    }

    // Collections Firestore
    public static final String COLLECTION_NGUOI_DUNG = "nguoi_dung";
    public static final String COLLECTION_THO_TRUC_TUYEN = "tho_truc_tuyen";
    public static final String COLLECTION_YEU_CAU = "yeu_cau_sua_chua";
    public static final String SUB_COLLECTION_BAO_GIA = "bao_gia";
    public static final String COLLECTION_BAO_HANH = "bao_hanh_danh_gia";

    // Vai trò người dùng (Roles)
    public static final String ROLE_KHACH_HANG = "KHACH_HANG";
    public static final String ROLE_CHU_TRO = "CHU_TRO";
    public static final String ROLE_THO = "THO";

    // Nhóm chuyên môn (Categories)
    public static final String CAT_DIEN = "DIEN";
    public static final String CAT_NUOC = "NUOC";
    public static final String CAT_DIEU_HOA = "DIEU_HOA";
    public static final String CAT_MAY_TINH = "MAY_TINH";
    public static final String CAT_GIA_DUNG = "GIA_DUNG";

    // Trạng thái yêu cầu sửa chữa (Request Statuses)
    public static final String STATUS_CHO_BAO_GIA = "CHO_BAO_GIA";
    public static final String STATUS_DA_CHOT = "DA_CHOT";
    public static final String STATUS_DANG_SUA = "DANG_SUA";
    public static final String STATUS_CHO_NGHIEM_THU = "CHO_NGHIEM_THU";
    public static final String STATUS_HOAN_THANH = "HOAN_THANH";
    public static final String STATUS_DA_HUY = "DA_HUY";

    // Trạng thái báo giá (Quote Statuses)
    public static final String QUOTE_CHO_DUYET = "CHO_DUYET";
    public static final String QUOTE_CHAP_NHAN = "CHAP_NHAN";
    public static final String QUOTE_TU_CHOI = "TU_CHOI";

    // Bán kính tìm kiếm thợ (km)
    public static final double DEFAULT_SEARCH_RADIUS_KM = 5.0;
}
