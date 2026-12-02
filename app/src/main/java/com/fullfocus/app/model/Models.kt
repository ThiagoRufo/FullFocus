package com.fullfocus.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode(val label: String, val subtitle: String) {
    AMOLED("AMOLED Preto", "Preto puro, máximo contraste e economia de bateria"),
    E_INK("E-Ink / Papel", "Fundo claro estilo papel para leitura sem fadiga"),
    SOFT_DARK("Escuro Suave", "Grafite discreto e confortável para qualquer ambiente")
}

@Serializable
enum class NotificationFilterMode(val label: String, val description: String) {
    OFF("Desativado", "Todas as notificações chegam normalmente"),
    FOCUS_ONLY("Apenas no Modo Foco", "Segura notificações distrativas durante sessões e agendamentos"),
    ALWAYS_DISTRACTING("Sempre filtrar distrativos", "Mantém apps distrativos sempre no resumo de notificações")
}

@Serializable
enum class GrayscaleMode(val label: String, val shortLabel: String, val description: String) {
    OFF("Desativado", "Off", "Tela em cores normais o tempo todo"),
    ON_DISTRACTING_APPS(
        "Apps Distrativos",
        "Distrativos",
        "Ativa escala de cinza automaticamente ao abrir um app distrativo e restaura as cores ao sair"
    ),
    DURING_FOCUS_MODE(
        "Durante Modo Foco",
        "No Foco",
        "Mantém o celular inteiro em preto e branco durante sessões de foco e agendamentos"
    ),
    ALWAYS(
        "Sempre Monocromático",
        "Sempre",
        "Mantém o sistema inteiro em escala de cinza para reduzir estímulos visuais"
    )
}

@Serializable
data class ShortFormBlockConfig(
    val blockInstagramReels: Boolean = true,
    val blockInstagramExplore: Boolean = false,
    val blockYouTubeShorts: Boolean = true,
    val blockFacebookReels: Boolean = false,
    val blockTikTokFeed: Boolean = false
) {
    val anyEnabled: Boolean
        get() = blockInstagramReels || blockInstagramExplore || blockYouTubeShorts || blockFacebookReels || blockTikTokFeed
}

@Serializable
enum class FocusProfileMode(val label: String, val description: String) {
    BLOCKLIST("Bloquear lista", "Bloqueia apenas os aplicativos marcados neste perfil"),
    ALLOWLIST("Permitir apenas lista", "Bloqueia tudo exceto os aplicativos essenciais escolhidos (+ ligações e alarme)")
}

@Serializable
data class FocusProfile(
    val id: String,
    val name: String,
    val description: String,
    val mode: FocusProfileMode = FocusProfileMode.BLOCKLIST,
    val packages: Set<String> = emptySet(),
    val defaultDurationMinutes: Int = 25,
    val defaultStrictMode: Boolean = false,
    val defaultSoundPresetId: String? = null
)

@Serializable
enum class FocusPhase {
    IDLE,
    FOCUS,
    POMODORO_WORK,
    POMODORO_BREAK
}

@Serializable
data class DailyIntention(
    val id: String,
    val text: String,
    val isDone: Boolean = false,
    val dateKey: String = ""
)

data class InstalledApp(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean = false
)

@Serializable
data class FocusSessionState(
    val phase: FocusPhase = FocusPhase.IDLE,
    val profileId: String = "work",
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val workDurationMinutes: Int = 25,
    val breakDurationMinutes: Int = 5,
    val completedPomodoros: Int = 0,
    val strictMode: Boolean = false,
    val blockSettingsInStrictMode: Boolean = false,
    val allowEmergencyChallenge: Boolean = true,
    val autoPlayAudio: Boolean = false
) {
    val isActive: Boolean
        get() = phase == FocusPhase.FOCUS || phase == FocusPhase.POMODORO_WORK

    val isRunningAnyPhase: Boolean
        get() = phase != FocusPhase.IDLE
}

@Serializable
data class FocusSchedule(
    val id: String,
    val name: String,
    val profileId: String = "work",
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    /** Days of week using ISO-8601 convention: 1 = Monday .. 7 = Sunday */
    val daysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5),
    val enabled: Boolean = false,
    val strictMode: Boolean = false
)

@Serializable
enum class BrainwaveType(
    val label: String,
    val frequencyTag: String,
    val carrierHz: Double,
    val beatHz: Double,
    val isIsochronic: Boolean = false,
    val requiresHeadphones: Boolean = true
) {
    NONE("Sem Onda", "Apenas ambiente", 0.0, 0.0, false, false),
    BETA_16HZ("Beta · Foco", "16 Hz", 200.0, 16.0, false, true),
    ALPHA_10HZ("Alfa · Fluxo", "10 Hz", 174.0, 10.0, false, true),
    GAMMA_40HZ("Gama · Memória", "40 Hz", 220.0, 40.0, false, true),
    THETA_6HZ("Teta · Calma", "6 Hz", 144.0, 6.0, false, true),
    ISOCHRONIC_18HZ("Isocrônico", "18 Hz · sem fones", 210.0, 18.0, true, false)
}

@Serializable
data class SoundMixConfig(
    val waveType: BrainwaveType = BrainwaveType.BETA_16HZ,
    val waveLevel: Float = 0.55f,
    val brownNoiseLevel: Float = 0.35f,
    val pinkNoiseLevel: Float = 0.0f,
    val rainLevel: Float = 0.45f,
    val droneLevel: Float = 0.20f
)

@Serializable
data class SoundPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val mix: SoundMixConfig,
    val isCustom: Boolean = false
)

data class AudioPlaybackState(
    val isPlaying: Boolean = false,
    val activePresetId: String = "preset_rain_brown_beta",
    val activePresetName: String = "Chuva + Marrom + Beta 16 Hz",
    val mix: SoundMixConfig = SoundMixConfig(),
    /** 0 means continuous/infinite playback until stopped manually */
    val durationMinutes: Int = 120,
    val remainingSeconds: Long = 0L,
    val masterVolume: Float = 0.65f
)

@Serializable
data class FilteredNotificationItem(
    val id: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMs: Long
)

@Serializable
data class DailyStatsRecord(
    val dateKey: String,
    val focusMinutes: Int = 0,
    val blockedAttempts: Int = 0,
    val mindfulTurnBacks: Int = 0,
    val completedIntentions: Int = 0
)

data class AppUsageItem(
    val packageName: String,
    val appName: String,
    val totalTimeMs: Long,
    val isDistracting: Boolean,
    val dailyBudgetMinutes: Int = 0
)

@Serializable
data class PersistedState(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val dailyIntentions: List<DailyIntention> = emptyList(),
    val favoritePackages: List<String> = emptyList(),
    val distractingPackages: Set<String> = emptySet(),
    val mindfulPausePackages: Set<String> = emptySet(),
    val mindfulPauseSeconds: Int = 8,
    /** Per-app daily time budget in minutes (e.g. "com.instagram.android" -> 20) */
    val dailyBudgetsMinutes: Map<String, Int> = emptyMap(),
    val shortFormConfig: ShortFormBlockConfig = ShortFormBlockConfig(),
    val grayscaleMode: GrayscaleMode = GrayscaleMode.OFF,
    val focusProfiles: List<FocusProfile> = defaultProfiles(),
    val selectedProfileId: String = "work",
    val focusSession: FocusSessionState = FocusSessionState(),
    val schedules: List<FocusSchedule> = defaultSchedules(),
    val notificationFilterMode: NotificationFilterMode = NotificationFilterMode.FOCUS_ONLY,
    val filteredNotifications: List<FilteredNotificationItem> = emptyList(),
    val dailyStatsHistory: Map<String, DailyStatsRecord> = emptyMap(),
    val temporaryGrants: Map<String, Long> = emptyMap(),
    val soundPresets: List<SoundPreset> = defaultSoundPresets(),
    val activeSoundPresetId: String = "preset_rain_brown_beta",
    val activeSoundMix: SoundMixConfig = defaultSoundPresets().first().mix,
    val selectedSoundDurationMinutes: Int = 120,
    val soundVolume: Float = 0.65f,
    val pomodoroChimeEnabled: Boolean = true,
    val initializedDefaults: Boolean = false
) {
    companion object {
        fun defaultProfiles(
            distractingPackages: Set<String> = emptySet(),
            studyAllowedPackages: Set<String> = emptySet()
        ): List<FocusProfile> = listOf(
            FocusProfile(
                id = "work",
                name = "Trabalho",
                description = "Bloqueia redes sociais, vídeos e jogos mantendo mensageiros e ferramentas de trabalho liberados.",
                mode = FocusProfileMode.BLOCKLIST,
                packages = distractingPackages,
                defaultDurationMinutes = 50,
                defaultStrictMode = false,
                defaultSoundPresetId = "preset_rain_brown_beta"
            ),
            FocusProfile(
                id = "study",
                name = "Estudos",
                description = "Modo lista branca: bloqueia tudo exceto seus apps de leitura, notas e PDF (+ ligações e alarme).",
                mode = FocusProfileMode.ALLOWLIST,
                packages = studyAllowedPackages,
                defaultDurationMinutes = 45,
                defaultStrictMode = true,
                defaultSoundPresetId = "preset_alpha_flow"
            ),
            FocusProfile(
                id = "sleep",
                name = "Sono",
                description = "Desconexão total: libera apenas Ligações, Emergência e Alarme até amanhecer.",
                mode = FocusProfileMode.ALLOWLIST,
                packages = emptySet(),
                defaultDurationMinutes = 480,
                defaultStrictMode = true,
                defaultSoundPresetId = "preset_theta_rest"
            )
        )

        fun defaultSchedules(): List<FocusSchedule> = listOf(
            FocusSchedule(
                id = "work_morning",
                name = "Trabalho Profundo",
                profileId = "work",
                startHour = 9,
                startMinute = 0,
                endHour = 12,
                endMinute = 0,
                daysOfWeek = setOf(1, 2, 3, 4, 5),
                enabled = false,
                strictMode = false
            ),
            FocusSchedule(
                id = "study_evening",
                name = "Estudos",
                profileId = "study",
                startHour = 19,
                startMinute = 0,
                endHour = 21,
                endMinute = 0,
                daysOfWeek = setOf(1, 2, 3, 4, 5),
                enabled = false,
                strictMode = false
            ),
            FocusSchedule(
                id = "sleep_winddown",
                name = "Sono & Desconexão",
                profileId = "sleep",
                startHour = 22,
                startMinute = 30,
                endHour = 7,
                endMinute = 0,
                daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7),
                enabled = false,
                strictMode = true
            )
        )

        fun defaultSoundPresets(): List<SoundPreset> = listOf(
            SoundPreset(
                id = "preset_rain_brown_beta",
                name = "Chuva + Marrom + Beta 16 Hz",
                subtitle = "Isolamento profundo com foco analítico",
                mix = SoundMixConfig(
                    waveType = BrainwaveType.BETA_16HZ,
                    waveLevel = 0.45f,
                    brownNoiseLevel = 0.42f,
                    pinkNoiseLevel = 0.0f,
                    rainLevel = 0.48f,
                    droneLevel = 0.18f
                )
            ),
            SoundPreset(
                id = "preset_beta_pure",
                name = "Foco Profundo · Beta 16 Hz",
                subtitle = "Ondas binaurais limpas para trabalho e código",
                mix = SoundMixConfig(
                    waveType = BrainwaveType.BETA_16HZ,
                    waveLevel = 0.72f,
                    brownNoiseLevel = 0.15f,
                    pinkNoiseLevel = 0.12f,
                    rainLevel = 0.0f,
                    droneLevel = 0.25f
                )
            ),
            SoundPreset(
                id = "preset_alpha_flow",
                name = "Fluxo Criativo · Alfa 10 Hz",
                subtitle = "Leitura prolongada, escrita e estudos calmos",
                mix = SoundMixConfig(
                    waveType = BrainwaveType.ALPHA_10HZ,
                    waveLevel = 0.65f,
                    brownNoiseLevel = 0.0f,
                    pinkNoiseLevel = 0.22f,
                    rainLevel = 0.25f,
                    droneLevel = 0.30f
                )
            ),
            SoundPreset(
                id = "preset_gamma_peak",
                name = "Alta Performance · Gama 40 Hz",
                subtitle = "Atenção sustentada e consolidação de memória",
                mix = SoundMixConfig(
                    waveType = BrainwaveType.GAMMA_40HZ,
                    waveLevel = 0.68f,
                    brownNoiseLevel = 0.20f,
                    pinkNoiseLevel = 0.10f,
                    rainLevel = 0.0f,
                    droneLevel = 0.22f
                )
            ),
            SoundPreset(
                id = "preset_theta_rest",
                name = "Descanso Mental · Teta 6 Hz",
                subtitle = "Pausas Pomodoro, meditação e sono",
                mix = SoundMixConfig(
                    waveType = BrainwaveType.THETA_6HZ,
                    waveLevel = 0.60f,
                    brownNoiseLevel = 0.25f,
                    pinkNoiseLevel = 0.0f,
                    rainLevel = 0.35f,
                    droneLevel = 0.35f
                )
            ),
            SoundPreset(
                id = "preset_brown_tdah",
                name = "Ruído Marrom Profundo",
                subtitle = "Grave aveludado contínuo para bloquear ruído externo",
                mix = SoundMixConfig(
                    waveType = BrainwaveType.NONE,
                    waveLevel = 0.0f,
                    brownNoiseLevel = 0.85f,
                    pinkNoiseLevel = 0.12f,
                    rainLevel = 0.0f,
                    droneLevel = 0.0f
                )
            ),
            SoundPreset(
                id = "preset_pink_natural",
                name = "Ruído Rosa + Chuva Suave",
                subtitle = "Espectro natural confortável por 8+ horas",
                mix = SoundMixConfig(
                    waveType = BrainwaveType.NONE,
                    waveLevel = 0.0f,
                    brownNoiseLevel = 0.15f,
                    pinkNoiseLevel = 0.55f,
                    rainLevel = 0.55f,
                    droneLevel = 0.0f
                )
            ),
            SoundPreset(
                id = "preset_isochronic_speaker",
                name = "Pulso Isocrônico 18 Hz",
                subtitle = "Funciona mesmo sem fones de ouvido",
                mix = SoundMixConfig(
                    waveType = BrainwaveType.ISOCHRONIC_18HZ,
                    waveLevel = 0.65f,
                    brownNoiseLevel = 0.35f,
                    pinkNoiseLevel = 0.0f,
                    rainLevel = 0.0f,
                    droneLevel = 0.15f
                )
            )
        )

        val knownDistractingPackages: Set<String> = setOf(
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.twitter.android",
            "com.facebook.katana",
            "com.facebook.orca",
            "com.google.android.youtube",
            "com.reddit.frontpage",
            "com.snapchat.android",
            "com.kwai.video",
            "com.instagram.barcelona",
            "tv.twitch.android.app",
            "com.netflix.mediaclient",
            "com.pinterest",
            "com.dts.freefireth",
            "com.supercell.clashroyale",
            "com.supercell.brawlstars",
            "com.roblox.client",
            "com.activision.callofduty.shooter"
        )

        val knownStudyAppPackages: Set<String> = setOf(
            "notion.id",
            "com.google.android.keep",
            "com.google.android.apps.docs",
            "com.google.android.apps.docs.editors.docs",
            "com.adobe.reader",
            "com.amazon.kindle",
            "com.ichi2.anki",
            "md.obsidian",
            "com.microsoft.office.onenote",
            "com.google.android.calculator",
            "com.sec.android.app.popupcalculator"
        )
    }
}
