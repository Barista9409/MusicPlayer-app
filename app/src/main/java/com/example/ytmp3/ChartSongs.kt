package com.example.ytmp3

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * ホームの「今週の急上昇」: YouTube Music の日本の急上昇(ここ数日で再生が伸びている曲)。
 * 取った結果は 6 時間覚えておく(ホームを開くたびに通信しない)。
 * 表示するのは、まだ知らない曲だけ(ライブラリにある・お気に入り・No Good・最近試聴した曲は外す)
 */
object ChartSongs {
    /** ランキングの全曲(順位順) */
    val all = MutableStateFlow<List<Searcher.Result>>(emptyList())
    val loading = MutableStateFlow(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var running = false
    private const val KEEP_MS = 6 * 3600_000L
    // 急上昇に変えたので、前の週間ランキングの覚えは使わない
    private const val KEY = "chart_trending"
    private const val KEY_AT = "chart_trending_at"
    private const val KEY_SRC = "chart_trending_src"
    private const val KEY_SEEN = "chart_trending_seen"
    /** どの一覧から出しているか(YouTube Music の一覧の名前。見出しに出す) */
    val source = MutableStateFlow("")
    /** 今ホームに出している曲(↻ を押すまで同じ並び) */
    @Volatile private var current: List<String> = emptyList()
    /** 今の曲を取った時のジャンル(変わったら並びを選び直す) */
    private var loadedFor: List<String>? = null
    /** 取れなかった時は、少し待ってから取り直す(ホームを描くたびに通信し続けないように) */
    @Volatile private var failedAt = 0L
    private const val RETRY_MS = 60_000L
    /** ↻ で一度出した曲(次はまだ出していない曲から選ぶ) */
    private val seen = LinkedHashSet<String>()
    private var prefs: android.content.SharedPreferences? = null

    // ───────── ジャンル(設定) ─────────

    private const val KEY_GENRES = "trend_genres"

    /** 設定で選んだジャンル(検索の「見つける」のジャンルの名前)。空 = 選ばない(急上昇) */
    fun genres(c: Context): List<String> =
        c.getSharedPreferences("settings", Context.MODE_PRIVATE).getString(KEY_GENRES, "").orEmpty()
            .split("\n").filter { it.isNotBlank() }

    /** ジャンルを変えたら、今の曲と「出した曲」を忘れて取り直す */
    fun setGenres(c: Context, titles: List<String>) {
        c.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
            .putString(KEY_GENRES, titles.joinToString("\n")).putString(KEY_SEEN, "")
            .putLong(KEY_AT, 0).apply() // 取り直しに失敗しても、前のジャンルの曲を 6 時間使い続けない
        seen.clear(); current = emptyList()
        refresh(c, force = true)
    }

    /** ホームの欄の見出し */
    fun title(c: Context): String = genres(c).let { g -> if (g.isEmpty()) "今週の急上昇" else "話題の曲 · " + g.joinToString("・") }

    fun refresh(c: Context, force: Boolean = false) {
        val p = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
        if (prefs == null) {
            prefs = p
            source.value = p.getString(KEY_SRC, "").orEmpty()
            seen += p.getString(KEY_SEEN, "").orEmpty().split(",").filter { it.isNotBlank() }
        }
        if (all.value.isEmpty()) all.value = read(p.getString(KEY, null))
        val now = System.currentTimeMillis()
        if (!force && all.value.isNotEmpty() && now - p.getLong(KEY_AT, 0) < KEEP_MS) return
        if (!force && now - failedAt < RETRY_MS) return
        // 取っている最中なら任せる(その間にジャンルが変わっていたら、取り終わった所で取り直す)
        synchronized(this) { if (running) return; running = true }
        loading.value = true
        val app = c.applicationContext
        scope.launch {
            do {
                val want = genres(app)
                try {
                    val known = Genres.load(app.getSharedPreferences("search", Context.MODE_PRIVATE))
                    val chosen = want.mapNotNull { t -> known.firstOrNull { it.title == t } }
                    val (title, songs) = if (chosen.isNotEmpty()) fetchGenres(chosen) else fetch()
                    failedAt = if (songs.isEmpty()) System.currentTimeMillis() else 0L
                    // 取っている間にジャンルが変わっていたら、この結果は使わない
                    if (songs.isNotEmpty() && genres(app) == want) {
                        if (loadedFor != want) { current = emptyList(); loadedFor = want }
                        source.value = title
                        all.value = songs
                        p.edit().putString(KEY, save(songs)).putLong(KEY_AT, System.currentTimeMillis()).putString(KEY_SRC, title).apply()
                    }
                } catch (e: Exception) {
                    failedAt = System.currentTimeMillis()
                    android.util.Log.w("ChartSongs", "ランキングを取れませんでした", e)
                }
            } while (!finish(app, want))
            loading.value = false
        }
    }

    /** 取り終わり。取っている間にジャンルが変わっていたら false(もう一度取る) */
    @Synchronized
    private fun finish(c: Context, want: List<String>): Boolean {
        if (genres(c) != want) return false
        running = false
        return true
    }

    /**
     * 選んだジャンルのプレイリスト(YouTube Music の「ジャンルとムード」、無ければ言葉で探したもの)から曲を集める。
     * 1 つのジャンルにつき上の 2 つのプレイリストから。ジャンルが偏らないよう交互に並べ、日ごとに並びを変える
     */
    private fun fetchGenres(gs: List<Genres.Genre>): Pair<String, List<Searcher.Result>> {
        val moods = runCatching { InnerTube.moods() }.getOrDefault(emptyList())
        val perGenre = gs.map { g ->
            runCatching { Genres.playlists(g, moods) }.getOrDefault(emptyList()).filter { it.isList }.take(2)
                .flatMap { l -> runCatching { InnerTube.listTracks(l) }.getOrDefault(emptyList()).take(60) }
                .filter { it.videoId != null }.distinctBy { it.videoId }
                .shuffled(java.util.Random(java.time.LocalDate.now().toEpochDay() + g.title.hashCode()))
        }
        val mixed = mutableListOf<Searcher.Result>()
        for (i in 0 until (perGenre.maxOfOrNull { it.size } ?: 0)) perGenre.forEach { l -> l.getOrNull(i)?.let { mixed += it } }
        return gs.joinToString("・") { it.title } + " のプレイリスト" to mixed.distinctBy { it.videoId }.take(200)
    }

    /**
     * ランキングのページから「急上昇」(ここ数日で再生が伸びている曲)の一覧を選んで、その曲を取る。
     * 無ければ週間の曲のランキング、それも無ければ最初の一覧
     */
    private fun fetch(): Pair<String, List<Searcher.Result>> {
        val lists = InnerTube.charts()
        val trending = lists.firstOrNull { l -> l.title.lowercase().let { t -> t.contains("急上昇") || t.contains("trending") } }
        val weekly = lists.firstOrNull { l -> l.title.lowercase().let { t -> t.contains("ソング") || t.contains("song") } }
        val songs = trending ?: weekly ?: lists.firstOrNull() ?: return "" to emptyList()
        return songs.title to InnerTube.listTracks(songs).filter { it.videoId != null }.distinctBy { it.videoId }.take(100)
    }

    /**
     * ホームに出す n 曲。↻ を押すまでは同じ曲(聴いた・No Good にした曲は抜ける)。
     * 選ぶ時は、↻ で前に出した曲を避けて、まだ出していない曲から順位順に
     */
    fun pick(n: Int = 30): List<Searcher.Result> {
        val ok = fresh()
        val byId = ok.associateBy { it.videoId }
        val kept = current.mapNotNull { byId[it] }
        if (kept.size >= minOf(10, ok.size) && kept.isNotEmpty()) return kept
        var unseen = ok.filter { it.videoId !in seen }
        // 出していない曲が少なくなったら、ひと回りしたので最初から
        if (unseen.size < minOf(n, ok.size)) { seen.clear(); unseen = ok }
        val chosen = unseen.take(n)
        current = chosen.mapNotNull { it.videoId }
        return chosen
    }

    /** ↻: 今の曲は「出した」ことにして、次はまだ出していない曲に入れ替える(ランキングも取り直す) */
    fun rotate(c: Context) {
        seen += current
        while (seen.size > 300) seen.remove(seen.first())
        current = emptyList()
        prefs?.edit()?.putString(KEY_SEEN, seen.joinToString(","))?.apply()
        refresh(c, force = true)
    }

    /** 表示してよい曲: まだ知らない曲だけ(順位順のまま) */
    fun fresh(): List<Searcher.Result> {
        val owned = VideoAlias.ownedIds(Repository.tracks.value)
        val recentStreams = PlayLog.recent().filter { it.kind == PlayLog.Kind.STREAM }.map { it.key }.toSet()
        return all.value.filter { r ->
            val v = r.videoId ?: return@filter false
            v !in owned && v !in recentStreams && !Liked.contains(v) && !NoGood.isSong(v) &&
                !NoGood.isArtist(Radio.mainArtist(r.artist)) && !LibraryMatch.hasSong(r.title, r.artist)
        }
    }

    private fun read(s: String?): List<Searcher.Result> {
        val a = runCatching { JSONArray(s ?: return emptyList()) }.getOrNull() ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
            val id = o.optString("id")
            Searcher.Result(Searcher.Kind.SONG, id, "https://music.youtube.com/watch?v=$id", o.optString("title"),
                o.optString("artist"), o.optLong("dur"), o.optString("thumb").ifBlank { null })
        }
    }

    private fun save(l: List<Searcher.Result>) = JSONArray().apply {
        l.forEach { r ->
            put(JSONObject().put("id", r.videoId).put("title", r.title).put("artist", r.artist)
                .put("dur", r.durationSec).put("thumb", r.thumb ?: ""))
        }
    }.toString()
}
