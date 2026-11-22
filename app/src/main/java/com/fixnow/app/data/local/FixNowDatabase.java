package com.fixnow.app.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.fixnow.app.data.model.BaoHanhDanhGia;

@Database(entities = {BaoHanhDanhGia.class}, version = 2, exportSchema = false)
@TypeConverters({Converters.class})
public abstract class FixNowDatabase extends RoomDatabase {

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE bao_hanh_danh_gia ADD COLUMN soDienThoaiTho TEXT");
        }
    };

    private static volatile FixNowDatabase INSTANCE;

    public abstract BaoHanhDao baoHanhDao();

    public static FixNowDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (FixNowDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            FixNowDatabase.class,
                            "fixnow_database"
                    ).addMigrations(MIGRATION_1_2)
                     .fallbackToDestructiveMigration()
                     .build();
                }
            }
        }
        return INSTANCE;
    }
}
