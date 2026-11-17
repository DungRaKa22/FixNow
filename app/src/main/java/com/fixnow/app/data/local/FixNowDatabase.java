package com.fixnow.app.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import com.fixnow.app.data.model.BaoHanhDanhGia;

@Database(entities = {BaoHanhDanhGia.class}, version = 1, exportSchema = false)
@TypeConverters({Converters.class})
public abstract class FixNowDatabase extends RoomDatabase {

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
                    ).fallbackToDestructiveMigration()
                     .build();
                }
            }
        }
        return INSTANCE;
    }
}
