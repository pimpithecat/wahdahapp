package world.taqwa.app.quran

enum class Revelation { MAKKI, MADANI }

data class Surah(
    val number: Int, val nameArabic: String, val nameLatin: String, val meaning: String,
    val revelation: Revelation, val ayahCount: Int, val startPage: Int, val startJuz: Int,
    /** Other Latin spellings the surah is known by (Tanzil's own, and common names such as
     * "Yaseen"); never shown, only matched by the Quran root's filter. */
    val aliases: List<String> = emptyList(),
)

/**
 * Which of [Surah.nameArabic] and [Surah.nameLatin] a caller should show, given whether the UI
 * itself is Arabic (spec §5.3's "Arabic names under an Arabic UI" rule) — a pure function so the
 * choice is unit-testable without a composable, unlike the isRtlLocale() check that feeds it.
 * The Arabic branch still requires [world.taqwa.app.design.mushafFamily] at the call site: this
 * only picks the string, never renders it.
 */
fun Surah.displayName(rtl: Boolean): String = if (rtl) nameArabic else nameLatin

/**
 * The surah's meaning in the interface's own language. The bundled database carries only the
 * English meaning ([Surah.meaning]); an Indonesian UI would otherwise show "The Opening" beside
 * "Al-Fatihah" while every other label on the screen is Indonesian. Keyed by surah number so the
 * lookup is cheap and needs no second database column; anything not listed (or a non-Indonesian
 * UI) falls back to the English meaning the database already provides.
 */
fun Surah.localizedMeaning(languageTag: String): String {
    val language = languageTag.substringBefore('-').substringBefore('_').lowercase()
    if (language != "id" && language != "in") return meaning
    return INDONESIAN_MEANINGS[number] ?: meaning
}

private val INDONESIAN_MEANINGS: Map<Int, String> = mapOf(
    1 to "Pembukaan",
    2 to "Sapi Betina",
    3 to "Keluarga Imran",
    4 to "Wanita",
    5 to "Jamuan",
    6 to "Binatang Ternak",
    7 to "Tempat Tertinggi",
    8 to "Harta Rampasan Perang",
    9 to "Pengampunan",
    10 to "Nabi Yunus",
    11 to "Nabi Hud",
    12 to "Nabi Yusuf",
    13 to "Guruh",
    14 to "Nabi Ibrahim",
    15 to "Bukit Hijir",
    16 to "Lebah",
    17 to "Perjalanan Malam",
    18 to "Gua",
    19 to "Maryam",
    20 to "Ta Ha",
    21 to "Para Nabi",
    22 to "Haji",
    23 to "Orang-orang Mukmin",
    24 to "Cahaya",
    25 to "Pembeda",
    26 to "Para Penyair",
    27 to "Semut",
    28 to "Kisah-kisah",
    29 to "Laba-laba",
    30 to "Romawi",
    31 to "Luqman",
    32 to "Sujud",
    33 to "Golongan Bersekutu",
    34 to "Saba",
    35 to "Pencipta",
    36 to "Ya Sin",
    37 to "Barisan-barisan",
    38 to "Sad",
    39 to "Rombongan",
    40 to "Yang Maha Pengampun",
    41 to "Yang Dijelaskan",
    42 to "Musyawarah",
    43 to "Perhiasan",
    44 to "Kabut",
    45 to "Yang Berlutut",
    46 to "Bukit-bukit Pasir",
    47 to "Nabi Muhammad",
    48 to "Kemenangan",
    49 to "Kamar-kamar",
    50 to "Qaf",
    51 to "Angin yang Menerbangkan",
    52 to "Bukit",
    53 to "Bintang",
    54 to "Bulan",
    55 to "Yang Maha Pemurah",
    56 to "Hari Kiamat",
    57 to "Besi",
    58 to "Wanita yang Menggugat",
    59 to "Pengusiran",
    60 to "Wanita yang Diuji",
    61 to "Barisan",
    62 to "Hari Jumat",
    63 to "Orang-orang Munafik",
    64 to "Hari Ditampakkan Kesalahan",
    65 to "Talak",
    66 to "Pengharaman",
    67 to "Kerajaan",
    68 to "Pena",
    69 to "Hari Kiamat",
    70 to "Tempat-tempat Naik",
    71 to "Nabi Nuh",
    72 to "Jin",
    73 to "Orang yang Berselimut",
    74 to "Orang yang Berkemul",
    75 to "Hari Berbangkit",
    76 to "Manusia",
    77 to "Yang Diutus",
    78 to "Berita Besar",
    79 to "Malaikat-malaikat yang Mencabut",
    80 to "Ia Bermuka Masam",
    81 to "Menggulung",
    82 to "Terbelah",
    83 to "Orang-orang yang Curang",
    84 to "Terbelah",
    85 to "Gugusan Bintang",
    86 to "Yang Datang di Malam Hari",
    87 to "Yang Maha Tinggi",
    88 to "Hari Pembalasan",
    89 to "Fajar",
    90 to "Negeri",
    91 to "Matahari",
    92 to "Malam",
    93 to "Duha",
    94 to "Melapangkan",
    95 to "Buah Tin",
    96 to "Segumpal Darah",
    97 to "Kemuliaan",
    98 to "Bukti Nyata",
    99 to "Kegoncangan",
    100 to "Kuda Perang",
    101 to "Hari Kiamat",
    102 to "Bermegah-megahan",
    103 to "Waktu Asar",
    104 to "Pengumpat",
    105 to "Gajah",
    106 to "Suku Quraisy",
    107 to "Barang yang Berguna",
    108 to "Nikmat yang Banyak",
    109 to "Orang-orang Kafir",
    110 to "Pertolongan",
    111 to "Api yang Bergejolak",
    112 to "Kemurnian Iman",
    113 to "Waktu Subuh",
    114 to "Manusia",
)

data class Ayah(val surah: Int, val number: Int, val text: String, val page: Int, val juz: Int, val hizbQuarter: Int, val sajdah: Int)

/** One search result (spec 2b §2.1): the ayah's own Arabic and, for a translation hit, the
 * translation text the match was found in. */
data class SearchHit(
    val surah: Int,
    val ayah: Int,
    val arabic: String,
    val translation: String?,
    /** The words of [arabic], by position, that an Arabic query found; empty for a translation hit. */
    val matchedWords: Set<Int> = emptySet(),
)

data class Juz(val number: Int, val startSurah: Int, val startAyah: Int)

enum class TextKind { TRANSLATION, TAFSIR, TRANSLITERATION }

data class TranslationInfo(val id: String, val language: String, val name: String, val translator: String, val licence: String, val sourceUrl: String, val kind: TextKind)

enum class LineType { SURAH, BASMALA, TEXT }

data class LineWord(val position: Int, val surah: Int, val ayah: Int, val word: Int, val text: String)

data class MushafLine(
    val line: Int, val type: LineType, val surah: Int?, val text: String?,
    val firstSurah: Int?, val firstAyah: Int?, val lastSurah: Int?, val lastAyah: Int?,
    val endsSurah: Boolean, val words: List<LineWord>,
)

data class MushafPage(val number: Int, val firstSurah: Int, val firstAyah: Int, val juz: Int, val lines: List<MushafLine>)
