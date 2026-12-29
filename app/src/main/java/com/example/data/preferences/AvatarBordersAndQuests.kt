package com.example.data.preferences

import androidx.annotation.StringRes
import com.example.R

object BorderIds {
    const val CLASSIC = "classic"
    const val EMERALD_PULSE = "emerald_pulse"
    const val CYBER_GOLD = "cyber_gold"
    const val AURORA_MESH = "aurora_mesh"
    const val CRYSTAL_HALO = "crystal_halo"
    const val DIAMOND_PRISM = "diamond_prism"
    const val QUANTUM_SINGULARITY = "quantum_singularity"
    const val SOLAR_FLARE = "solar_flare"
    const val OBSIDIAN_VOID = "obsidian_void"
    const val CELESTIAL_CROWN = "celestial_crown"
    const val CYBER_MATRIX = "cyber_matrix"
    const val PRISMATIC_NEBULA = "prismatic_nebula"
    const val ASTRAL_RIPPLE = "astral_ripple"
    const val CRIMSON_ECLIPSE = "crimson_eclipse"

    val allIds = setOf(
        CLASSIC,
        EMERALD_PULSE,
        CYBER_GOLD,
        AURORA_MESH,
        CRYSTAL_HALO,
        DIAMOND_PRISM,
        QUANTUM_SINGULARITY,
        SOLAR_FLARE,
        OBSIDIAN_VOID,
        CELESTIAL_CROWN,
        CYBER_MATRIX,
        PRISMATIC_NEBULA,
        ASTRAL_RIPPLE,
        CRIMSON_ECLIPSE,
    )

    fun sanitize(id: String?): String {
        val clean = id?.trim().orEmpty()
        return if (clean in allIds) clean else CLASSIC
    }
}

object AnimatedBannerIds {
    const val NONE = "none"
    const val CALM_AURORA = "calm_aurora"
    const val SIGNAL_DRIFT = "signal_drift"
    const val STARLIGHT_DUST = "starlight_dust"
    const val SOFT_PULSE = "soft_pulse"
    const val MINIMAL_HORIZON = "minimal_horizon"

    val allIds = setOf(
        NONE,
        CALM_AURORA,
        SIGNAL_DRIFT,
        STARLIGHT_DUST,
        SOFT_PULSE,
        MINIMAL_HORIZON,
    )

    fun sanitize(id: String?): String {
        val clean = id?.trim()?.lowercase().orEmpty()
        return if (clean in allIds) clean else NONE
    }
}

data class AnimatedBannerSpec(
    val id: String,
    @StringRes val nameRes: Int,
)

object BadgeIds {
    const val OG_PIONEER = "og_pioneer"
    const val TOP_CHAT = "top_chat"
    const val VOICE_MAESTRO = "voice_maestro"
    const val STICKER_MASTER = "sticker_master"
    const val SECURITY_EXPERT = "security_expert"
    const val STORY_CREATOR = "story_creator"
    const val CALL_CHAMPION = "call_champion"
    const val DUAL_LINK = "dual_link"
    const val DIAMOND_VIP = "diamond_vip"
    const val MASTER_ADMIN = "master_admin"

    val allIds = setOf(
        OG_PIONEER,
        TOP_CHAT,
        VOICE_MAESTRO,
        STICKER_MASTER,
        SECURITY_EXPERT,
        STORY_CREATOR,
        CALL_CHAMPION,
        DUAL_LINK,
        DIAMOND_VIP,
        MASTER_ADMIN,
    )
}

data class AvatarBorderSpec(
    val id: String,
    @StringRes val nameRes: Int,
    @StringRes val unlockHintRes: Int,
    val isExclusiveVip: Boolean = false,
    val isElite: Boolean = false,
)

data class BadgeSpec(
    val id: String,
    @StringRes val nameRes: Int,
    @StringRes val descRes: Int,
)

data class QuestProgress(
    val voiceNotesSent: Int = 0,
    val stickersCreated: Int = 0,
    val documentsSent: Int = 0,
    val encryptedMessagesSent: Int = 0,
    val roomsJoinedOrCreated: Int = 0,
    val storiesShared: Int = 0,
    val voiceCallsCompleted: Int = 0,
)

data class QuestDefinition(
    val id: String,
    val rewardBorderId: String,
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val targetCount: Int,
    val progressSelector: (QuestProgress) -> Int,
)

object AvatarBordersCatalog {
    val allBorders: List<AvatarBorderSpec> = listOf(
        AvatarBorderSpec(
            id = BorderIds.CLASSIC,
            nameRes = R.string.border_classic_name,
            unlockHintRes = R.string.border_classic_hint,
        ),
        AvatarBorderSpec(
            id = BorderIds.EMERALD_PULSE,
            nameRes = R.string.border_emerald_name,
            unlockHintRes = R.string.border_emerald_hint,
        ),
        AvatarBorderSpec(
            id = BorderIds.CYBER_GOLD,
            nameRes = R.string.border_cyber_gold_name,
            unlockHintRes = R.string.border_cyber_gold_hint,
        ),
        AvatarBorderSpec(
            id = BorderIds.AURORA_MESH,
            nameRes = R.string.border_aurora_name,
            unlockHintRes = R.string.border_aurora_hint,
        ),
        AvatarBorderSpec(
            id = BorderIds.CRYSTAL_HALO,
            nameRes = R.string.border_crystal_name,
            unlockHintRes = R.string.border_crystal_hint,
        ),
        AvatarBorderSpec(
            id = BorderIds.DIAMOND_PRISM,
            nameRes = R.string.border_diamond_name,
            unlockHintRes = R.string.border_diamond_hint,
            isExclusiveVip = true,
        ),
        AvatarBorderSpec(
            id = BorderIds.QUANTUM_SINGULARITY,
            nameRes = R.string.border_quantum_name,
            unlockHintRes = R.string.border_quantum_hint,
            isElite = true,
        ),
        AvatarBorderSpec(
            id = BorderIds.SOLAR_FLARE,
            nameRes = R.string.border_solar_name,
            unlockHintRes = R.string.border_solar_hint,
            isElite = true,
        ),
        AvatarBorderSpec(
            id = BorderIds.OBSIDIAN_VOID,
            nameRes = R.string.border_obsidian_name,
            unlockHintRes = R.string.border_obsidian_hint,
            isElite = true,
        ),
        AvatarBorderSpec(
            id = BorderIds.CELESTIAL_CROWN,
            nameRes = R.string.border_celestial_name,
            unlockHintRes = R.string.border_celestial_hint,
            isElite = true,
        ),
        AvatarBorderSpec(
            id = BorderIds.CYBER_MATRIX,
            nameRes = R.string.border_matrix_name,
            unlockHintRes = R.string.border_matrix_hint,
            isElite = true,
        ),
        AvatarBorderSpec(
            id = BorderIds.PRISMATIC_NEBULA,
            nameRes = R.string.border_prismatic_name,
            unlockHintRes = R.string.border_prismatic_hint,
            isElite = true,
        ),
        AvatarBorderSpec(
            id = BorderIds.ASTRAL_RIPPLE,
            nameRes = R.string.border_astral_ripple_name,
            unlockHintRes = R.string.border_astral_ripple_hint,
            isElite = true,
        ),
        AvatarBorderSpec(
            id = BorderIds.CRIMSON_ECLIPSE,
            nameRes = R.string.border_crimson_eclipse_name,
            unlockHintRes = R.string.border_crimson_eclipse_hint,
            isElite = true,
        ),
    )

    val allBadges: List<BadgeSpec> = listOf(
        BadgeSpec(BadgeIds.OG_PIONEER, R.string.badge_og_name, R.string.badge_og_desc),
        BadgeSpec(BadgeIds.TOP_CHAT, R.string.badge_top_chat_name, R.string.badge_top_chat_desc),
        BadgeSpec(BadgeIds.VOICE_MAESTRO, R.string.badge_voice_name, R.string.badge_voice_desc),
        BadgeSpec(BadgeIds.STICKER_MASTER, R.string.badge_sticker_name, R.string.badge_sticker_desc),
        BadgeSpec(BadgeIds.SECURITY_EXPERT, R.string.badge_security_name, R.string.badge_security_desc),
        BadgeSpec(BadgeIds.STORY_CREATOR, R.string.badge_story_name, R.string.badge_story_desc),
        BadgeSpec(BadgeIds.CALL_CHAMPION, R.string.badge_call_name, R.string.badge_call_desc),
        BadgeSpec(BadgeIds.DUAL_LINK, R.string.badge_dual_link_name, R.string.badge_dual_link_desc),
        BadgeSpec(BadgeIds.DIAMOND_VIP, R.string.badge_vip_name, R.string.badge_vip_desc),
        BadgeSpec(BadgeIds.MASTER_ADMIN, R.string.badge_admin_name, R.string.badge_admin_desc),
    )

    val allQuests: List<QuestDefinition> = listOf(
        QuestDefinition(
            id = "quest_voice_note",
            rewardBorderId = BorderIds.EMERALD_PULSE,
            titleRes = R.string.quest_voice_title,
            descRes = R.string.quest_voice_desc,
            targetCount = 1,
            progressSelector = { it.voiceNotesSent },
        ),
        QuestDefinition(
            id = "quest_sticker_maker",
            rewardBorderId = BorderIds.CYBER_GOLD,
            titleRes = R.string.quest_sticker_title,
            descRes = R.string.quest_sticker_desc,
            targetCount = 1,
            progressSelector = { it.stickersCreated },
        ),
        QuestDefinition(
            id = "quest_document_share",
            rewardBorderId = BorderIds.AURORA_MESH,
            titleRes = R.string.quest_document_title,
            descRes = R.string.quest_document_desc,
            targetCount = 1,
            progressSelector = { it.documentsSent },
        ),
        QuestDefinition(
            id = "quest_encrypted_messenger",
            rewardBorderId = BorderIds.CRYSTAL_HALO,
            titleRes = R.string.quest_encrypted_title,
            descRes = R.string.quest_encrypted_desc,
            targetCount = 10,
            progressSelector = { it.encryptedMessagesSent + it.roomsJoinedOrCreated * 2 },
        ),
        QuestDefinition(
            id = "quest_quantum",
            rewardBorderId = BorderIds.QUANTUM_SINGULARITY,
            titleRes = R.string.quest_quantum_title,
            descRes = R.string.quest_quantum_desc,
            targetCount = 50,
            progressSelector = { it.voiceNotesSent + it.stickersCreated * 2 + it.documentsSent },
        ),
        QuestDefinition(
            id = "quest_solar",
            rewardBorderId = BorderIds.SOLAR_FLARE,
            titleRes = R.string.quest_solar_title,
            descRes = R.string.quest_solar_desc,
            targetCount = 100,
            progressSelector = { it.encryptedMessagesSent },
        ),
        QuestDefinition(
            id = "quest_obsidian",
            rewardBorderId = BorderIds.OBSIDIAN_VOID,
            titleRes = R.string.quest_obsidian_title,
            descRes = R.string.quest_obsidian_desc,
            targetCount = 50,
            progressSelector = { it.roomsJoinedOrCreated * 5 + it.storiesShared },
        ),
        QuestDefinition(
            id = "quest_celestial",
            rewardBorderId = BorderIds.CELESTIAL_CROWN,
            titleRes = R.string.quest_celestial_title,
            descRes = R.string.quest_celestial_desc,
            targetCount = 200,
            progressSelector = { it.encryptedMessagesSent + it.storiesShared * 3 + it.voiceCallsCompleted * 10 },
        ),
        QuestDefinition(
            id = "quest_matrix",
            rewardBorderId = BorderIds.CYBER_MATRIX,
            titleRes = R.string.quest_matrix_title,
            descRes = R.string.quest_matrix_desc,
            targetCount = 40,
            progressSelector = { it.storiesShared },
        ),
        QuestDefinition(
            id = "quest_prismatic",
            rewardBorderId = BorderIds.PRISMATIC_NEBULA,
            titleRes = R.string.quest_prismatic_title,
            descRes = R.string.quest_prismatic_desc,
            targetCount = 100,
            progressSelector = { it.encryptedMessagesSent + it.storiesShared * 4 + it.voiceCallsCompleted * 10 },
        ),
        QuestDefinition(
            id = "quest_astral_ripple",
            rewardBorderId = BorderIds.ASTRAL_RIPPLE,
            titleRes = R.string.quest_astral_ripple_title,
            descRes = R.string.quest_astral_ripple_desc,
            targetCount = 30,
            progressSelector = { it.storiesShared * 3 + it.roomsJoinedOrCreated * 4 + it.voiceNotesSent * 2 },
        ),
        QuestDefinition(
            id = "quest_crimson_eclipse",
            rewardBorderId = BorderIds.CRIMSON_ECLIPSE,
            titleRes = R.string.quest_crimson_eclipse_title,
            descRes = R.string.quest_crimson_eclipse_desc,
            targetCount = 8,
            progressSelector = { it.voiceCallsCompleted + it.stickersCreated },
        ),
    )

    fun borderById(id: String?): AvatarBorderSpec {
        val clean = BorderIds.sanitize(id)
        return allBorders.firstOrNull { it.id == clean } ?: allBorders.first()
    }

    fun badgeById(id: String?): BadgeSpec? {
        val clean = id?.trim().orEmpty()
        return allBadges.firstOrNull { it.id == clean }
    }

    fun unlockedBordersFor(
        progress: QuestProgress,
        email: String? = null,
        storedGrants: Set<String> = emptySet(),
    ): Set<String> = buildSet {
        add(BorderIds.CLASSIC)
        addAll(storedGrants.filter { it in BorderIds.allIds })
        allQuests.forEach { quest ->
            if (quest.progressSelector(progress) >= quest.targetCount) {
                add(quest.rewardBorderId)
            }
        }
        if (isDiamondVipEmail(email)) {
            addAll(BorderIds.allIds)
        }
    }

    fun earnedBadgesForProgress(
        progress: QuestProgress,
        email: String? = null,
        storedGrants: Set<String> = emptySet(),
    ): Set<String> = buildSet {
        add(BadgeIds.OG_PIONEER)
        if (progress.encryptedMessagesSent >= 25) add(BadgeIds.TOP_CHAT)
        if (progress.voiceNotesSent >= 3) add(BadgeIds.VOICE_MAESTRO)
        if (progress.stickersCreated >= 3) add(BadgeIds.STICKER_MASTER)
        if (progress.roomsJoinedOrCreated >= 3 || progress.encryptedMessagesSent >= 15) add(BadgeIds.SECURITY_EXPERT)
        if (progress.storiesShared >= 10) add(BadgeIds.STORY_CREATOR)
        if (progress.voiceCallsCompleted >= 5) add(BadgeIds.CALL_CHAMPION)
        if (!email.isNullOrBlank()) add(BadgeIds.DUAL_LINK)
        if (isDiamondVipEmail(email)) {
            addAll(BadgeIds.allIds)
        }
        storedGrants.filter { it in BadgeIds.allIds }.forEach { add(it) }
    }

    fun isDiamondVipEmail(email: String?): Boolean {
        val normalized = email?.trim()?.lowercase().orEmpty()
        return normalized == "eyediamond89@gmail.com" || normalized == "eyediamond89@gmail" ||
               normalized == "akujeramitambahjordan@gmail.com" || normalized == "akujeramitambahjordan@gmail"
    }
}

object AnimatedBannerCatalog {
    val allBanners: List<AnimatedBannerSpec> = listOf(
        AnimatedBannerSpec(AnimatedBannerIds.NONE, R.string.banner_anim_none),
        AnimatedBannerSpec(AnimatedBannerIds.CALM_AURORA, R.string.banner_anim_aurora),
        AnimatedBannerSpec(AnimatedBannerIds.SIGNAL_DRIFT, R.string.banner_anim_signal),
        AnimatedBannerSpec(AnimatedBannerIds.STARLIGHT_DUST, R.string.banner_anim_starlight),
        AnimatedBannerSpec(AnimatedBannerIds.SOFT_PULSE, R.string.banner_anim_pulse),
        AnimatedBannerSpec(AnimatedBannerIds.MINIMAL_HORIZON, R.string.banner_anim_horizon),
    )
}
