package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PeerEntity::class, ConversationEntity::class, MessageEntity::class, StoryEntity::class],
    version = 7,
    exportSchema = false,
)
abstract class NearChatDatabase : RoomDatabase() {
    abstract fun nearChatDao(): NearChatDao

    companion object {
        @Volatile
        private var INSTANCE: NearChatDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE peers ADD COLUMN publicKeyBase64 TEXT")
                db.execSQL("ALTER TABLE peers ADD COLUMN firebaseUid TEXT")
                db.execSQL("ALTER TABLE conversations ADD COLUMN transportMode TEXT NOT NULL DEFAULT 'NEARBY'")
                db.execSQL("ALTER TABLE conversations ADD COLUMN peerPublicKeyBase64 TEXT")
                db.execSQL("ALTER TABLE conversations ADD COLUMN roomKeyBase64 TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN encrypted INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE peers ADD COLUMN userNumber TEXT")
                db.execSQL("ALTER TABLE conversations ADD COLUMN peerUserNumber TEXT")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE peers ADD COLUMN avatarBorderId TEXT NOT NULL DEFAULT 'classic'")
                db.execSQL("ALTER TABLE peers ADD COLUMN bannerThumbnailBase64 TEXT")
                db.execSQL("ALTER TABLE conversations ADD COLUMN avatarBorderId TEXT NOT NULL DEFAULT 'classic'")
                db.execSQL("ALTER TABLE conversations ADD COLUMN bannerThumbnailBase64 TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN senderBorderId TEXT NOT NULL DEFAULT 'classic'")
                db.execSQL("ALTER TABLE messages ADD COLUMN durationMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN stickerLabel TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN readAt INTEGER")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE peers ADD COLUMN bio TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE peers ADD COLUMN socialLink TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE peers ADD COLUMN gender TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE peers ADD COLUMN badgesCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE conversations ADD COLUMN groupDescription TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE conversations ADD COLUMN memberRolesJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE conversations ADD COLUMN blockedPeerIdsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS stories (" +
                        "id TEXT NOT NULL PRIMARY KEY, " +
                        "authorUid TEXT NOT NULL, " +
                        "authorName TEXT NOT NULL, " +
                        "authorAvatarColorIndex INTEGER NOT NULL DEFAULT 0, " +
                        "authorBorderId TEXT NOT NULL DEFAULT 'classic', " +
                        "authorBadgesCsv TEXT NOT NULL DEFAULT '', " +
                        "text TEXT NOT NULL DEFAULT '', " +
                        "mediaType TEXT NOT NULL DEFAULT 'TEXT_GRADIENT', " +
                        "gradientIndex INTEGER NOT NULL DEFAULT 0, " +
                        "mediaBase64 TEXT, " +
                        "viewersCsv TEXT NOT NULL DEFAULT '', " +
                        "createdAt INTEGER NOT NULL, " +
                        "expiresAt INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stories_expiresAt ON stories(expiresAt)")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE peers ADD COLUMN animatedBannerStyle TEXT NOT NULL DEFAULT 'none'")
                db.execSQL("ALTER TABLE conversations ADD COLUMN memberDirectoryJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stories ADD COLUMN fontStyle TEXT NOT NULL DEFAULT 'clean'")
                db.execSQL("ALTER TABLE stories ADD COLUMN textAlign TEXT NOT NULL DEFAULT 'center'")
                db.execSQL("ALTER TABLE stories ADD COLUMN reactionsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stories ADD COLUMN viewerTimestampsJson TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN reactionsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE messages ADD COLUMN editedAt INTEGER")
                db.execSQL("ALTER TABLE messages ADD COLUMN forwardedFromName TEXT")
            }
        }

        fun getInstance(context: Context): NearChatDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NearChatDatabase::class.java,
                    "nearchat.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
