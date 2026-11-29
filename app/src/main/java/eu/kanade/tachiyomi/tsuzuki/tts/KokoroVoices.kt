package eu.kanade.tachiyomi.tsuzuki.tts

import tachiyomi.core.common.preference.PreferenceStore
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * The Kokoro voice packs. STANDARD is Kokoro v1.1 (three English voices); MORE is Kokoro v1.0 with 27 English
 * voices, male ones included (owner 2026-11-29: "add the more English and male voices pack"). Both use the same
 * reviewed CMUdict lexicon; each has its own model, voice table and manifest.
 */
internal enum class KokoroVoicePack(val id: String, val manifestAsset: String, val url: String) {
    STANDARD(
        "kokoro-cmu-v1",
        "kokoro-test-manifest.json",
        "https://github.com/Manojx2005/Tsuzuki/releases/download/voices-v1/kokoro-cmu-v1.zip",
    ),
    MORE(
        "kokoro-v1en",
        "kokoro-v1en-manifest.json",
        "https://github.com/Manojx2005/Tsuzuki/releases/download/voices-v2/kokoro-v1en.zip",
    ),
    ;

    companion object {
        fun of(id: String?): KokoroVoicePack = entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

internal enum class KokoroAccent { US_FEMALE, US_MALE, UK_FEMALE, UK_MALE }

/** One voice: a speaker id in [pack]'s `voices.bin` (ids from the model's `speaker2id` metadata). */
internal data class KokoroVoice(
    val pack: KokoroVoicePack,
    val speaker: Int,
    val name: String,
    val accent: KokoroAccent,
) {
    val key: String get() = "${pack.id}:$speaker"
}

internal val KOKORO_VOICES: List<KokoroVoice> = buildList {
    val standard = KokoroVoicePack.STANDARD
    add(KokoroVoice(standard, 0, "Maple", KokoroAccent.US_FEMALE))
    add(KokoroVoice(standard, 1, "Sol", KokoroAccent.US_FEMALE))
    add(KokoroVoice(standard, 2, "Vale", KokoroAccent.UK_FEMALE))
    val more = KokoroVoicePack.MORE
    listOf("Alloy", "Aoede", "Bella", "Heart", "Jessica", "Kore", "Nicole", "Nova", "River", "Sarah", "Sky")
        .forEachIndexed { i, name -> add(KokoroVoice(more, i, name, KokoroAccent.US_FEMALE)) }
    // 19 (am_santa) is a novelty voice and is left out.
    listOf("Adam", "Echo", "Eric", "Fenrir", "Liam", "Michael", "Onyx", "Puck")
        .forEachIndexed { i, name -> add(KokoroVoice(more, 11 + i, name, KokoroAccent.US_MALE)) }
    listOf("Alice", "Emma", "Isabella", "Lily")
        .forEachIndexed { i, name -> add(KokoroVoice(more, 20 + i, name, KokoroAccent.UK_FEMALE)) }
    listOf("Daniel", "Fable", "George", "Lewis")
        .forEachIndexed { i, name -> add(KokoroVoice(more, 24 + i, name, KokoroAccent.UK_MALE)) }
}

/** "pack:speaker"; empty means the standard pack's voice from the older [kokoroSpeakerPreference]. */
internal fun kokoroVoicePreference() = Injekt.get<PreferenceStore>().getString("tsz_kokoro_voice", "")

internal fun kokoroVoiceFor(key: String, legacySpeaker: Int): KokoroVoice =
    KOKORO_VOICES.firstOrNull { it.key == key }
        ?: KOKORO_VOICES.first { it.pack == KokoroVoicePack.STANDARD && it.speaker == legacySpeaker.coerceIn(0, 2) }

internal fun currentKokoroVoice(): KokoroVoice =
    kokoroVoiceFor(kokoroVoicePreference().get(), kokoroSpeakerPreference().get())
