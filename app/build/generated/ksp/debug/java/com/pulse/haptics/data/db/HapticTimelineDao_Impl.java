package com.pulse.haptics.data.db;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.EntityUpsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class HapticTimelineDao_Impl implements HapticTimelineDao {
  private final RoomDatabase __db;

  private final SharedSQLiteStatement __preparedStmtOfDelete;

  private final EntityUpsertionAdapter<HapticTimelineEntity> __upsertionAdapterOfHapticTimelineEntity;

  public HapticTimelineDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__preparedStmtOfDelete = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM haptic_timelines WHERE songId = ?";
        return _query;
      }
    };
    this.__upsertionAdapterOfHapticTimelineEntity = new EntityUpsertionAdapter<HapticTimelineEntity>(new EntityInsertionAdapter<HapticTimelineEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT INTO `haptic_timelines` (`songId`,`bpm`,`eventsJson`,`generatedAtMs`,`sourceLastModified`,`analysisVersion`) VALUES (?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final HapticTimelineEntity entity) {
        statement.bindString(1, entity.getSongId());
        statement.bindDouble(2, entity.getBpm());
        statement.bindString(3, entity.getEventsJson());
        statement.bindLong(4, entity.getGeneratedAtMs());
        statement.bindLong(5, entity.getSourceLastModified());
        statement.bindLong(6, entity.getAnalysisVersion());
      }
    }, new EntityDeletionOrUpdateAdapter<HapticTimelineEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE `haptic_timelines` SET `songId` = ?,`bpm` = ?,`eventsJson` = ?,`generatedAtMs` = ?,`sourceLastModified` = ?,`analysisVersion` = ? WHERE `songId` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final HapticTimelineEntity entity) {
        statement.bindString(1, entity.getSongId());
        statement.bindDouble(2, entity.getBpm());
        statement.bindString(3, entity.getEventsJson());
        statement.bindLong(4, entity.getGeneratedAtMs());
        statement.bindLong(5, entity.getSourceLastModified());
        statement.bindLong(6, entity.getAnalysisVersion());
        statement.bindString(7, entity.getSongId());
      }
    });
  }

  @Override
  public Object delete(final String songId, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDelete.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, songId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDelete.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object upsert(final HapticTimelineEntity entity,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __upsertionAdapterOfHapticTimelineEntity.upsert(entity);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object get(final String songId,
      final Continuation<? super HapticTimelineEntity> $completion) {
    final String _sql = "SELECT * FROM haptic_timelines WHERE songId = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, songId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<HapticTimelineEntity>() {
      @Override
      @Nullable
      public HapticTimelineEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfSongId = CursorUtil.getColumnIndexOrThrow(_cursor, "songId");
          final int _cursorIndexOfBpm = CursorUtil.getColumnIndexOrThrow(_cursor, "bpm");
          final int _cursorIndexOfEventsJson = CursorUtil.getColumnIndexOrThrow(_cursor, "eventsJson");
          final int _cursorIndexOfGeneratedAtMs = CursorUtil.getColumnIndexOrThrow(_cursor, "generatedAtMs");
          final int _cursorIndexOfSourceLastModified = CursorUtil.getColumnIndexOrThrow(_cursor, "sourceLastModified");
          final int _cursorIndexOfAnalysisVersion = CursorUtil.getColumnIndexOrThrow(_cursor, "analysisVersion");
          final HapticTimelineEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpSongId;
            _tmpSongId = _cursor.getString(_cursorIndexOfSongId);
            final float _tmpBpm;
            _tmpBpm = _cursor.getFloat(_cursorIndexOfBpm);
            final String _tmpEventsJson;
            _tmpEventsJson = _cursor.getString(_cursorIndexOfEventsJson);
            final long _tmpGeneratedAtMs;
            _tmpGeneratedAtMs = _cursor.getLong(_cursorIndexOfGeneratedAtMs);
            final long _tmpSourceLastModified;
            _tmpSourceLastModified = _cursor.getLong(_cursorIndexOfSourceLastModified);
            final int _tmpAnalysisVersion;
            _tmpAnalysisVersion = _cursor.getInt(_cursorIndexOfAnalysisVersion);
            _result = new HapticTimelineEntity(_tmpSongId,_tmpBpm,_tmpEventsJson,_tmpGeneratedAtMs,_tmpSourceLastModified,_tmpAnalysisVersion);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
