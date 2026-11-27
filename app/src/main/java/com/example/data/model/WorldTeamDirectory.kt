package com.example.data.model

import java.util.Locale

data class DirectoryTeamEntry(
    val persianName: String,
    val englishName: String,
    val leagueTitle: String,
    val logoUrl: String = "",
    val aliases: List<String> = emptyList(),
    val sport: Int = 1
)

/**
 * Curated reference directory of major Iranian, Asian, European, American, and international
 * football clubs and national teams with Persian/English names, common aliases, and official
 * CDN crest URLs. Merged with live search APIs (ESPN, TheSportsDB, Varzesh3) so searching
 * any team in Persian or English responds instantaneously and accurately.
 */
object WorldTeamDirectory {

    private fun espnSoccerLogo(id: Int): String =
        "https://a.espncdn.com/i/teamlogos/soccer/500/$id.png"

    val entries: List<DirectoryTeamEntry> = listOf(
        // Spain — La Liga
        DirectoryTeamEntry("بارسلونا", "Barcelona", "لالیگا اسپانیا", espnSoccerLogo(83), listOf("بارسا", "اف سی بارسلونا", "barca", "fc barcelona", "fcb")),
        DirectoryTeamEntry("رئال مادرید", "Real Madrid", "لالیگا اسپانیا", espnSoccerLogo(86), listOf("رئال", "مادرید", "real", "rmcf")),
        DirectoryTeamEntry("اتلتیکو مادرید", "Atletico Madrid", "لالیگا اسپانیا", espnSoccerLogo(106), listOf("اتلتیکو", "atletico", "atleti")),
        DirectoryTeamEntry("سویا", "Sevilla", "لالیگا اسپانیا", espnSoccerLogo(243), listOf("سه‌ویا", "sevilla fc")),
        DirectoryTeamEntry("والنسیا", "Valencia", "لالیگا اسپانیا", espnSoccerLogo(94), listOf("valencia cf")),
        DirectoryTeamEntry("ویارئال", "Villarreal", "لالیگا اسپانیا", espnSoccerLogo(102), listOf("villarreal cf")),
        DirectoryTeamEntry("رئال بتیس", "Real Betis", "لالیگا اسپانیا", espnSoccerLogo(244), listOf("بتیس", "betis")),
        DirectoryTeamEntry("رئال سوسیداد", "Real Sociedad", "لالیگا اسپانیا", espnSoccerLogo(89), listOf("سوسیداد", "sociedad")),
        DirectoryTeamEntry("اتلتیک بیلبائو", "Athletic Club", "لالیگا اسپانیا", espnSoccerLogo(93), listOf("بیلبائو", "athletic bilbao", "bilbao")),
        DirectoryTeamEntry("خیرونا", "Girona", "لالیگا اسپانیا", espnSoccerLogo(9812), listOf("جیرونا", "girona fc")),

        // England — Premier League
        DirectoryTeamEntry("لیورپول", "Liverpool", "لیگ برتر انگلیس", espnSoccerLogo(364), listOf("لیور", "lfc", "liverpool fc")),
        DirectoryTeamEntry("منچستر سیتی", "Manchester City", "لیگ برتر انگلیس", espnSoccerLogo(382), listOf("من سیتی", "سیتی", "منچسترسیتی", "man city", "mcfc")),
        DirectoryTeamEntry("آرسنال", "Arsenal", "لیگ برتر انگلیس", espnSoccerLogo(359), listOf("ارسنال", "توپچی ها", "arsenal fc")),
        DirectoryTeamEntry("چلسی", "Chelsea", "لیگ برتر انگلیس", espnSoccerLogo(363), listOf("chelsea fc")),
        DirectoryTeamEntry("منچستر یونایتد", "Manchester United", "لیگ برتر انگلیس", espnSoccerLogo(360), listOf("من یونایتد", "یونایتد", "منچستریونایتد", "man united", "man utd", "mufc")),
        DirectoryTeamEntry("تاتنهام", "Tottenham Hotspur", "لیگ برتر انگلیس", espnSoccerLogo(367), listOf("تاتنهام هاتسپر", "اسپرز", "spurs", "tottenham")),
        DirectoryTeamEntry("نیوکاسل", "Newcastle United", "لیگ برتر انگلیس", espnSoccerLogo(361), listOf("نیوکاسل یونایتد", "newcastle")),
        DirectoryTeamEntry("استون ویلا", "Aston Villa", "لیگ برتر انگلیس", espnSoccerLogo(362), listOf("ویلا", "villa")),
        DirectoryTeamEntry("وستهام", "West Ham United", "لیگ برتر انگلیس", espnSoccerLogo(371), listOf("وست هم", "west ham")),
        DirectoryTeamEntry("برایتون", "Brighton & Hove Albion", "لیگ برتر انگلیس", espnSoccerLogo(331), listOf("brighton")),
        DirectoryTeamEntry("فولام", "Fulham", "لیگ برتر انگلیس", espnSoccerLogo(370), listOf("fulham fc")),
        DirectoryTeamEntry("ناتینگهام فارست", "Nottingham Forest", "لیگ برتر انگلیس", espnSoccerLogo(393), listOf("ناتینگهام", "فارست", "nottingham")),
        DirectoryTeamEntry("کریستال پالاس", "Crystal Palace", "لیگ برتر انگلیس", espnSoccerLogo(384), listOf("پالاس", "palace")),
        DirectoryTeamEntry("اورتون", "Everton", "لیگ برتر انگلیس", espnSoccerLogo(368), listOf("everton fc")),
        DirectoryTeamEntry("برنتفورد", "Brentford", "لیگ برتر انگلیس", espnSoccerLogo(337), listOf("brentford fc")),
        DirectoryTeamEntry("ولورهمپتون", "Wolverhampton Wanderers", "لیگ برتر انگلیس", espnSoccerLogo(380), listOf("ولوز", "wolves")),
        DirectoryTeamEntry("بورنموث", "AFC Bournemouth", "لیگ برتر انگلیس", espnSoccerLogo(349), listOf("bournemouth")),
        DirectoryTeamEntry("لسترسیتی", "Leicester City", "لیگ برتر انگلیس", espnSoccerLogo(375), listOf("لستر سیتی", "لستر", "leicester")),

        // Italy — Serie A
        DirectoryTeamEntry("اینتر میلان", "Inter Milan", "سری آ ایتالیا", espnSoccerLogo(110), listOf("اینتر", "اینترمیلان", "inter", "internazionale")),
        DirectoryTeamEntry("آث میلان", "AC Milan", "سری آ ایتالیا", espnSoccerLogo(103), listOf("میلان", "اث میلان", "milan")),
        DirectoryTeamEntry("یوونتوس", "Juventus", "سری آ ایتالیا", espnSoccerLogo(111), listOf("یووه", "juve")),
        DirectoryTeamEntry("ناپولی", "Napoli", "سری آ ایتالیا", espnSoccerLogo(114), listOf("ssc napoli")),
        DirectoryTeamEntry("آاس رم", "AS Roma", "سری آ ایتالیا", espnSoccerLogo(104), listOf("رم", "ااس رم", "roma")),
        DirectoryTeamEntry("لاتزیو", "Lazio", "سری آ ایتالیا", espnSoccerLogo(112), listOf("ss lazio")),
        DirectoryTeamEntry("آتالانتا", "Atalanta", "سری آ ایتالیا", espnSoccerLogo(105), listOf("اتالانتا")),
        DirectoryTeamEntry("فیورنتینا", "Fiorentina", "سری آ ایتالیا", espnSoccerLogo(109), listOf("acf fiorentina")),
        DirectoryTeamEntry("بولونیا", "Bologna", "سری آ ایتالیا", espnSoccerLogo(107), listOf("bologna fc")),

        // Germany — Bundesliga
        DirectoryTeamEntry("بایرن مونیخ", "Bayern Munich", "بوندسلیگا آلمان", espnSoccerLogo(132), listOf("بایرن", "bayern", "fc bayern")),
        DirectoryTeamEntry("بروسیا دورتموند", "Borussia Dortmund", "بوندسلیگا آلمان", espnSoccerLogo(124), listOf("دورتموند", "bvb", "dortmund")),
        DirectoryTeamEntry("بایر لورکوزن", "Bayer Leverkusen", "بوندسلیگا آلمان", espnSoccerLogo(131), listOf("لورکوزن", "leverkusen")),
        DirectoryTeamEntry("لایپزیگ", "RB Leipzig", "بوندسلیگا آلمان", espnSoccerLogo(11420), listOf("لایپزیش", "ار بی لایپزیگ", "leipzig")),
        DirectoryTeamEntry("اشتوتگارت", "VfB Stuttgart", "بوندسلیگا آلمان", espnSoccerLogo(134), listOf("stuttgart")),
        DirectoryTeamEntry("آینتراخت فرانکفورت", "Eintracht Frankfurt", "بوندسلیگا آلمان", espnSoccerLogo(125), listOf("فرانکفورت", "frankfurt")),

        // France & Rest of Europe
        DirectoryTeamEntry("پاری سن ژرمن", "Paris Saint-Germain", "لیگ یک فرانسه", espnSoccerLogo(160), listOf("پاریس", "پی اس جی", "psg", "paris")),
        DirectoryTeamEntry("المپیک مارسی", "Marseille", "لیگ یک فرانسه", espnSoccerLogo(176), listOf("مارسی", "om", "olympique marseille")),
        DirectoryTeamEntry("المپیک لیون", "Lyon", "لیگ یک فرانسه", espnSoccerLogo(167), listOf("لیون", "ol", "olympique lyonnais")),
        DirectoryTeamEntry("موناکو", "AS Monaco", "لیگ یک فرانسه", espnSoccerLogo(174), listOf("monaco")),
        DirectoryTeamEntry("لیل", "Lille", "لیگ یک فرانسه", espnSoccerLogo(166), listOf("losc")),
        DirectoryTeamEntry("آژاکس", "Ajax", "اردیویسه هلند", espnSoccerLogo(139), listOf("اژاکس", "ajax amsterdam")),
        DirectoryTeamEntry("پی‌اس‌وی آیندهوون", "PSV Eindhoven", "اردیویسه هلند", espnSoccerLogo(148), listOf("ایندهوون", "آیندهوون", "psv")),
        DirectoryTeamEntry("فاینورد", "Feyenoord", "اردیویسه هلند", espnSoccerLogo(142), listOf("feyenoord rotterdam")),
        DirectoryTeamEntry("بنفیکا", "Benfica", "لیگ برتر پرتغال", espnSoccerLogo(1929), listOf("sl benfica")),
        DirectoryTeamEntry("پورتو", "FC Porto", "لیگ برتر پرتغال", espnSoccerLogo(437), listOf("porto")),
        DirectoryTeamEntry("اسپورتینگ لیسبون", "Sporting CP", "لیگ برتر پرتغال", espnSoccerLogo(2250), listOf("اسپورتینگ", "sporting lisbon", "sporting")),
        DirectoryTeamEntry("گالاتاسرای", "Galatasaray", "سوپرلیگ ترکیه", espnSoccerLogo(432), listOf("گالا")),
        DirectoryTeamEntry("فنرباغچه", "Fenerbahce", "سوپرلیگ ترکیه", espnSoccerLogo(436), listOf("فنر")),
        DirectoryTeamEntry("بشیکتاش", "Besiktas", "سوپرلیگ ترکیه", espnSoccerLogo(1895), listOf("besiktas jk")),
        DirectoryTeamEntry("سلتیک", "Celtic", "لیگ برتر اسکاتلند", espnSoccerLogo(256), listOf("celtic fc")),
        DirectoryTeamEntry("رنجرز", "Rangers", "لیگ برتر اسکاتلند", espnSoccerLogo(257), listOf("rangers fc")),

        // Iran — Persian Gulf Pro League
        DirectoryTeamEntry("پرسپولیس", "Persepolis", "لیگ برتر خلیج فارس", "", listOf("پرسپولیس تهران", "قرمزپوشان", "perspolis")),
        DirectoryTeamEntry("استقلال", "Esteghlal", "لیگ برتر خلیج فارس", "", listOf("استقلال تهران", "آبی پوشان", "esteghlal fc")),
        DirectoryTeamEntry("سپاهان", "Sepahan", "لیگ برتر خلیج فارس", "", listOf("سپاهان اصفهان", "sepahan sc")),
        DirectoryTeamEntry("تراکتور", "Tractor", "لیگ برتر خلیج فارس", "", listOf("تراکتور تبریز", "تراکتورسازی", "tractor sc")),
        DirectoryTeamEntry("فولاد خوزستان", "Foolad", "لیگ برتر خلیج فارس", "", listOf("فولاد", "foolad fc")),
        DirectoryTeamEntry("گل گهر سیرجان", "Gol Gohar", "لیگ برتر خلیج فارس", "", listOf("گل گهر", "سیرجان")),
        DirectoryTeamEntry("ذوب آهن", "Zob Ahan", "لیگ برتر خلیج فارس", "", listOf("ذوب آهن اصفهان")),
        DirectoryTeamEntry("ملوان", "Malavan", "لیگ برتر خلیج فارس", "", listOf("ملوان بندر انزلی")),
        DirectoryTeamEntry("آلومینیوم اراک", "Aluminium Arak", "لیگ برتر خلیج فارس", "", listOf("آلومینیوم", "اراک")),
        DirectoryTeamEntry("نساجی مازندران", "Nassaji Mazandaran", "لیگ برتر خلیج فارس", "", listOf("نساجی")),
        DirectoryTeamEntry("شمس آذر قزوین", "Shams Azar", "لیگ برتر خلیج فارس", "", listOf("شمس آذر")),
        DirectoryTeamEntry("مس رفسنجان", "Mes Rafsanjan", "لیگ برتر خلیج فارس", "", listOf("مس")),
        DirectoryTeamEntry("خیبر خرم آباد", "Kheybar Khorramabad", "لیگ برتر خلیج فارس", "", listOf("خیبر")),
        DirectoryTeamEntry("چادرملو اردکان", "Chadormalu", "لیگ برتر خلیج فارس", "", listOf("چادرملو")),
        DirectoryTeamEntry("استقلال خوزستان", "Esteghlal Khuzestan", "لیگ برتر خلیج فارس", "", listOf()),
        DirectoryTeamEntry("هوادار", "Havadar", "لیگ برتر خلیج فارس", "", listOf()),

        // Saudi Pro League, MLS & South America
        DirectoryTeamEntry("الهلال", "Al-Hilal", "لیگ حرفه‌ای عربستان", espnSoccerLogo(3941), listOf("هلال", "al hilal", "alhilal")),
        DirectoryTeamEntry("النصر", "Al-Nassr", "لیگ حرفه‌ای عربستان", espnSoccerLogo(817), listOf("نصر", "al nassr", "alnassr")),
        DirectoryTeamEntry("الاتحاد", "Al-Ittihad", "لیگ حرفه‌ای عربستان", espnSoccerLogo(2462), listOf("اتحاد", "al ittihad")),
        DirectoryTeamEntry("الاهلی عربستان", "Al-Ahli", "لیگ حرفه‌ای عربستان", espnSoccerLogo(830), listOf("الاهلی", "al ahli")),
        DirectoryTeamEntry("اینتر میامی", "Inter Miami CF", "لیگ MLS آمریکا", espnSoccerLogo(18059), listOf("میامی", "inter miami")),
        DirectoryTeamEntry("بوکا جونیورز", "Boca Juniors", "لیگ برتر آرژانتین", espnSoccerLogo(5), listOf("بوکا", "boca")),
        DirectoryTeamEntry("ریور پلاته", "River Plate", "لیگ برتر آرژانتین", espnSoccerLogo(16), listOf("ریور", "river")),
        DirectoryTeamEntry("فلامینگو", "Flamengo", "سری آ برزیل", espnSoccerLogo(819), listOf("flamengo")),
        DirectoryTeamEntry("پالمیراس", "Palmeiras", "سری آ برزیل", espnSoccerLogo(2029), listOf("palmeiras")),
        DirectoryTeamEntry("سانتوس", "Santos", "سری آ برزیل", espnSoccerLogo(2674), listOf("santos fc")),

        // Top National Teams
        DirectoryTeamEntry("تیم ملی ایران", "Iran", "تیم‌های ملی", espnSoccerLogo(469), listOf("ایران", "تیم ملی", "team melli")),
        DirectoryTeamEntry("تیم ملی آرژانتین", "Argentina", "تیم‌های ملی", espnSoccerLogo(202), listOf("آرژانتین", "ارژانتین")),
        DirectoryTeamEntry("تیم ملی برزیل", "Brazil", "تیم‌های ملی", espnSoccerLogo(205), listOf("برزیل")),
        DirectoryTeamEntry("تیم ملی فرانسه", "France", "تیم‌های ملی", espnSoccerLogo(478), listOf("فرانسه")),
        DirectoryTeamEntry("تیم ملی انگلیس", "England", "تیم‌های ملی", espnSoccerLogo(448), listOf("انگلیس", "انگلستان")),
        DirectoryTeamEntry("تیم ملی اسپانیا", "Spain", "تیم‌های ملی", espnSoccerLogo(164), listOf("اسپانیا")),
        DirectoryTeamEntry("تیم ملی آلمان", "Germany", "تیم‌های ملی", espnSoccerLogo(481), listOf("آلمان", "المان")),
        DirectoryTeamEntry("تیم ملی پرتغال", "Portugal", "تیم‌های ملی", espnSoccerLogo(482), listOf("پرتغال")),
        DirectoryTeamEntry("تیم ملی ایتالیا", "Italy", "تیم‌های ملی", espnSoccerLogo(162), listOf("ایتالیا")),
        DirectoryTeamEntry("تیم ملی هلند", "Netherlands", "تیم‌های ملی", espnSoccerLogo(449), listOf("هلند", "holland")),
        DirectoryTeamEntry("تیم ملی بلژیک", "Belgium", "تیم‌های ملی", espnSoccerLogo(459), listOf("بلژیک")),
        DirectoryTeamEntry("تیم ملی کرواسی", "Croatia", "تیم‌های ملی", espnSoccerLogo(477), listOf("کرواسی")),
        DirectoryTeamEntry("تیم ملی اروگوئه", "Uruguay", "تیم‌های ملی", espnSoccerLogo(212), listOf("اروگوئه")),
        DirectoryTeamEntry("تیم ملی مراکش", "Morocco", "تیم‌های ملی", espnSoccerLogo(2869), listOf("مراکش")),
        DirectoryTeamEntry("تیم ملی ژاپن", "Japan", "تیم‌های ملی", espnSoccerLogo(627), listOf("ژاپن")),
        DirectoryTeamEntry("تیم ملی کره جنوبی", "South Korea", "تیم‌های ملی", espnSoccerLogo(451), listOf("کره جنوبی", "کره", "korea"))
    )

    private data class IndexedEntry(
        val entry: DirectoryTeamEntry,
        val normFa: String,
        val normEn: String,
        val normAliases: List<String>,
        val normLeague: String,
        val allNormTerms: List<String>
    )

    private val indexedEntries: List<IndexedEntry> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        entries.map { entry ->
            val nFa = normalize(entry.persianName)
            val nEn = normalize(entry.englishName)
            val nAliases = entry.aliases.map { normalize(it) }.filter { it.isNotBlank() }
            val nLeague = normalize(entry.leagueTitle)
            IndexedEntry(
                entry = entry,
                normFa = nFa,
                normEn = nEn,
                normAliases = nAliases,
                normLeague = nLeague,
                allNormTerms = buildList(2 + nAliases.size) {
                    if (nFa.isNotBlank()) add(nFa)
                    if (nEn.isNotBlank()) add(nEn)
                    addAll(nAliases)
                }
            )
        }
    }

    private val lookupByNormTerm: Map<String, IndexedEntry> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val map = HashMap<String, IndexedEntry>(entries.size * 4)
        for (indexed in indexedEntries) {
            for (term in indexed.allNormTerms) {
                map.putIfAbsent(term, indexed)
            }
        }
        map
    }

    /** Zero-Regex single-pass Persian/English normalizer (safe on UI thread). */
    fun normalize(raw: String): String {
        val len = raw.length
        if (len == 0) return ""
        val sb = StringBuilder(len)
        var prevSpace = true
        for (i in 0 until len) {
            val mapped = when (val c = raw[i]) {
                'ي' -> 'ی'
                'ك' -> 'ک'
                'آ', 'أ', 'إ' -> 'ا'
                'ة' -> 'ه'
                '\u200C', '-' -> ' '
                else -> if (c in 'A'..'Z') (c.code + 32).toChar() else c
            }
            if (mapped.isWhitespace()) {
                if (!prevSpace) {
                    sb.append(' ')
                    prevSpace = true
                }
            } else {
                sb.append(mapped)
                prevSpace = false
            }
        }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.setLength(sb.length - 1)
        }
        return sb.toString()
    }

    fun findEntryByName(name: String): DirectoryTeamEntry? {
        val norm = normalize(name)
        if (norm.isEmpty()) return null
        return lookupByNormTerm[norm]?.entry
    }

    fun canonicalKey(name: String): String {
        val norm = normalize(name)
        if (norm.isEmpty()) return ""
        return lookupByNormTerm[norm]?.normFa ?: norm
    }

    fun areTeamNamesEquivalent(first: String, second: String): Boolean {
        val a = normalize(first)
        val b = normalize(second)
        if (a.isEmpty() || b.isEmpty()) return false
        if (a == b) return true
        val canonA = lookupByNormTerm[a]?.normFa ?: a
        val canonB = lookupByNormTerm[b]?.normFa ?: b
        return canonA == canonB
    }

    fun resolveEnglishQuery(rawQuery: String): String {
        val norm = normalize(rawQuery)
        if (norm.isEmpty()) return ""
        // 1. O(1) exact alias/name match
        lookupByNormTerm[norm]?.let { return it.entry.englishName }
        // 2. Prefix match (e.g., "بارس" -> "Barcelona")
        for (indexed in indexedEntries) {
            if (indexed.allNormTerms.any { it.startsWith(norm) }) {
                return indexed.entry.englishName
            }
        }
        // 3. Contains match
        for (indexed in indexedEntries) {
            if (indexed.allNormTerms.any { term -> term.contains(norm) || (term.length >= 3 && norm.contains(term)) }) {
                return indexed.entry.englishName
            }
        }
        return rawQuery.trim()
    }

    fun search(rawQuery: String, limit: Int = 18): List<TeamSearchResult> {
        val norm = normalize(rawQuery)
        if (norm.isEmpty()) return emptyList()

        data class Scored(val entry: DirectoryTeamEntry, val score: Int)

        val matches = ArrayList<Scored>(16)
        for (indexed in indexedEntries) {
            val score = when {
                indexed.normFa == norm || indexed.normEn == norm || indexed.normAliases.any { it == norm } -> 100
                indexed.normFa.startsWith(norm) || indexed.normEn.startsWith(norm) -> 85
                indexed.normAliases.any { it.startsWith(norm) } -> 75
                indexed.normFa.contains(norm) || indexed.normEn.contains(norm) -> 60
                indexed.normAliases.any { it.contains(norm) } -> 50
                norm.length >= 3 && (norm.contains(indexed.normFa) || norm.contains(indexed.normEn)) -> 45
                norm.length >= 3 && indexed.normLeague.contains(norm) -> 30
                else -> 0
            }
            if (score > 0) matches.add(Scored(indexed.entry, score))
        }

        matches.sortWith(
            compareByDescending<Scored> { it.score }
                .thenByDescending { it.entry.logoUrl.isNotBlank() }
        )

        val count = minOf(limit, matches.size)
        val out = ArrayList<TeamSearchResult>(count)
        for (i in 0 until count) {
            val entry = matches[i].entry
            out.add(
                TeamSearchResult(
                    team = TeamInfo(name = entry.persianName, logoUrl = entry.logoUrl),
                    leagueTitle = entry.leagueTitle,
                    sport = entry.sport
                )
            )
        }
        return out
    }

    private val cachedPopularTeams: List<TeamSearchResult> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        entries.take(14).map { entry ->
            TeamSearchResult(
                team = TeamInfo(name = entry.persianName, logoUrl = entry.logoUrl),
                leagueTitle = entry.leagueTitle,
                sport = entry.sport
            )
        }
    }

    fun featuredPopularTeams(limit: Int = 12): List<TeamSearchResult> =
        if (limit <= cachedPopularTeams.size) cachedPopularTeams.take(limit)
        else entries.take(limit).map { entry ->
            TeamSearchResult(
                team = TeamInfo(name = entry.persianName, logoUrl = entry.logoUrl),
                leagueTitle = entry.leagueTitle,
                sport = entry.sport
            )
        }
}
