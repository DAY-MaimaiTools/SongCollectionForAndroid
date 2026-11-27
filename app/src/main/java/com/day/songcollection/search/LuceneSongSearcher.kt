package com.day.songcollection.search

import com.day.songcollection.data.model.ANALYZER_VERSION
import com.day.songcollection.data.model.DisabledQueryConverter
import com.day.songcollection.data.model.INDEX_SCHEMA_VERSION
import com.day.songcollection.data.model.IndexMeta
import com.day.songcollection.data.model.QueryConverter
import com.day.songcollection.data.model.SearchIndexConfig
import com.day.songcollection.data.model.SearchOptions
import com.day.songcollection.data.model.Song
import com.day.songcollection.data.model.SongSearcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.lucene.analysis.Analyzer
import org.apache.lucene.analysis.core.LowerCaseFilter
import org.apache.lucene.analysis.TokenStream
import org.apache.lucene.analysis.miscellaneous.PerFieldAnalyzerWrapper
import org.apache.lucene.analysis.ngram.EdgeNGramTokenizer
import org.apache.lucene.analysis.ngram.NGramTokenizer
import org.apache.lucene.document.Document
import org.apache.lucene.document.Field
import org.apache.lucene.document.StringField
import org.apache.lucene.document.TextField
import org.apache.lucene.index.DirectoryReader
import org.apache.lucene.index.IndexWriter
import org.apache.lucene.index.IndexWriterConfig
import org.apache.lucene.index.Term
import org.apache.lucene.search.BooleanClause
import org.apache.lucene.search.BooleanQuery
import org.apache.lucene.search.BoostQuery
import org.apache.lucene.search.DisjunctionMaxQuery
import org.apache.lucene.search.FuzzyQuery
import org.apache.lucene.search.IndexSearcher
import org.apache.lucene.search.PrefixQuery
import org.apache.lucene.search.Query
import org.apache.lucene.search.TermQuery
import org.apache.lucene.search.similarities.BM25Similarity
import org.apache.lucene.store.Directory
import org.apache.lucene.store.NIOFSDirectory
import org.json.JSONObject
import java.io.File

private const val F_SONG_ID = "song_id"
private const val F_TITLE = "title"
private const val F_TITLE_EXACT = "title_exact"
private const val F_TITLE_PREFIX = "title_prefix"
private const val F_ALIASES = "aliases"
private const val F_NUMERIC_ALIAS_EXACT = "numeric_alias_exact"
private const val F_ALIASES_PREFIX = "aliases_prefix"
private const val F_ARTIST = "artist"
private const val F_NOTE_DESIGNERS = "note_designers"
private const val F_TITLE_PY = "title_pinyin"
private const val F_ALIASES_PY = "aliases_pinyin"

class NGramAnalyzer(private val minGram: Int, private val maxGram: Int) : Analyzer() {
    override fun createComponents(fieldName: String): TokenStreamComponents {
        val tokenizer = NGramTokenizer(minGram, maxGram)
        val filter: TokenStream = LowerCaseFilter(tokenizer)
        return TokenStreamComponents(tokenizer, filter)
    }
}

class PrefixAnalyzer(private val minGram: Int, private val maxGram: Int) : Analyzer() {
    override fun createComponents(fieldName: String): TokenStreamComponents {
        val tokenizer = EdgeNGramTokenizer(minGram, maxGram)
        val filter: TokenStream = LowerCaseFilter(tokenizer)
        return TokenStreamComponents(tokenizer, filter)
    }
}

object QueryNormalizer {
    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input.trim()) {
            sb.append(
                when {
                    ch in '\uFF01'..'\uFF5E' -> (ch.code - 0xFEE0).toChar()
                    ch == '　' -> ' '
                    else -> ch
                }
            )
        }
        return sb.toString()
            .lowercase()
            .replace(Regex("[\\p{Punct}&&[^']]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun compact(text: String): String = text.replace(" ", "")
}

class LuceneSongSearcher(
    private val indexDir: File,
    private val loadSongs: () -> List<Song>,
    private val songDataVersion: () -> Int,
    private val config: SearchIndexConfig = SearchIndexConfig(),
    private val converter: QueryConverter = DisabledQueryConverter()
) : SongSearcher {
    private val mutex = Mutex()
    private val analyzer: Analyzer = PerFieldAnalyzerWrapper(
        NGramAnalyzer(config.minGramSize, config.maxGramSize),
        mapOf(
            F_TITLE to NGramAnalyzer(config.minGramSize, config.maxGramSize),
            F_TITLE_PREFIX to PrefixAnalyzer(config.minGramSize, config.maxGramSize),
            F_ALIASES to NGramAnalyzer(config.minGramSize, config.maxGramSize),
            F_ALIASES_PREFIX to PrefixAnalyzer(config.minGramSize, config.maxGramSize),
            F_ARTIST to NGramAnalyzer(config.minGramSize, config.maxGramSize),
            F_NOTE_DESIGNERS to NGramAnalyzer(config.minGramSize, config.maxGramSize),
            F_TITLE_PY to NGramAnalyzer(config.minGramSize, config.maxGramSize),
            F_ALIASES_PY to NGramAnalyzer(config.minGramSize, config.maxGramSize)
        )
    )

    @Volatile private var searcher: IndexSearcher? = null
    @Volatile private var directory: Directory? = null

    suspend fun ensureReady(songs: Iterable<Song>, version: Int) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                if (!openIfValid(version)) {
                    indexDir.deleteRecursively()
                    buildIndex(indexDir, songs, version)
                    open(indexDir)
                }
            }
        }
    }

    override suspend fun rebuild(songs: Iterable<Song>) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val tmp = File(indexDir.parentFile, "${indexDir.name}-new")
                try {
                    tmp.deleteRecursively()
                    buildIndex(tmp, songs, songDataVersion())
                    close()
                    if (indexDir.exists()) indexDir.deleteRecursively()
                    if (!tmp.renameTo(indexDir)) {
                        tmp.copyRecursively(indexDir, overwrite = true)
                        tmp.deleteRecursively()
                    }
                    open(indexDir)
                } catch (_: Exception) {
                    tmp.deleteRecursively()
                    if (searcher == null) {
                        try {
                            open(indexDir)
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }
    }

    override suspend fun search(query: String, options: SearchOptions): List<Song> {
        return withContext(Dispatchers.Default) {
            try {
                searchInternal(query, options)
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    fun close() {
        try {
            searcher?.indexReader?.close()
            directory?.close()
        } catch (_: Exception) {
        }
        searcher = null
        directory = null
    }

    private fun searchInternal(query: String, options: SearchOptions): List<Song> {
        val songs = loadSongs()
        val normalized = QueryNormalizer.normalize(query)
        if (normalized.isEmpty()) return songs.reversed()
        if (options.limit <= 0) return emptyList()
        val byId = songs.associateBy { it.id }
        val isNumeric = normalized.all { it.isDigit() }
        val rawId = if (isNumeric) normalized.toIntOrNull() else null
        val idMatch = rawId?.let { raw ->
            val lxns = if (raw > 10000) raw % 10000 else raw
            byId[lxns] ?: byId[raw]
        }
        val searcher = this.searcher ?: return listOfNotNull(idMatch)
        var ids = queryIds(searcher, buildQuery(normalized, fuzzy = false), options.limit)
        if (!isNumeric && options.enableFuzzy && ids.size < 10 && normalized.length >= 3) {
            val fuzzyIds = queryIds(searcher, buildQuery(normalized, fuzzy = true), options.limit)
            ids = (ids + fuzzyIds).distinct()
        }
        if (idMatch != null) ids = listOf(idMatch.id) + ids.filterNot { it == idMatch.id }
        return ids.mapNotNull { byId[it] }.take(options.limit)
    }

    private fun queryIds(searcher: IndexSearcher, query: Query, limit: Int): List<Int> {
        val hits = searcher.search(query, limit)
        val ids = ArrayList<Int>(hits.scoreDocs.size)
        for (sd in hits.scoreDocs) {
            val id = searcher.doc(sd.doc).get(F_SONG_ID)?.toIntOrNull() ?: continue
            if (id !in ids) ids.add(id)
        }
        return ids
    }

    private fun buildQuery(normalized: String, fuzzy: Boolean): Query {
        val tokens = normalized.split(" ").filter { it.isNotEmpty() }
        val builder = BooleanQuery.Builder()
        builder.add(BoostQuery(TermQuery(Term(F_TITLE_EXACT, normalized)), config.titleExactBoost), BooleanClause.Occur.SHOULD)
        builder.add(BoostQuery(TermQuery(Term(F_NUMERIC_ALIAS_EXACT, normalized)), config.aliasesBoost), BooleanClause.Occur.SHOULD)
        builder.add(fieldDismax(normalized), BooleanClause.Occur.SHOULD)
        for (token in tokens) {
            builder.add(fieldDismax(token), BooleanClause.Occur.SHOULD)
        }
        if (tokens.size >= 2) {
            val bothTitle = BooleanQuery.Builder()
            tokens.forEach { bothTitle.add(TermQuery(Term(F_TITLE, it)), BooleanClause.Occur.MUST) }
            builder.add(BoostQuery(bothTitle.build(), 40f), BooleanClause.Occur.SHOULD)
        }
        builder.setMinimumNumberShouldMatch(1)
        if (fuzzy) {
            val fq = BooleanQuery.Builder()
            fq.add(FuzzyQuery(Term(F_TITLE, normalized), 1), BooleanClause.Occur.SHOULD)
            tokens.forEach { token ->
                if (token.length >= 3) {
                    fq.add(FuzzyQuery(Term(F_TITLE, token), 1), BooleanClause.Occur.SHOULD)
                    fq.add(FuzzyQuery(Term(F_ALIASES, token), 1), BooleanClause.Occur.SHOULD)
                    fq.add(FuzzyQuery(Term(F_ARTIST, token), 1), BooleanClause.Occur.SHOULD)
                }
            }
            builder.add(fq.build(), BooleanClause.Occur.SHOULD)
        }
        val pinyin = converter.convertToPinyin(normalized)
        if (!pinyin.isNullOrEmpty()) {
            builder.add(BoostQuery(TermQuery(Term(F_TITLE_PY, pinyin)), config.titlePinyinBoost), BooleanClause.Occur.SHOULD)
            builder.add(BoostQuery(TermQuery(Term(F_ALIASES_PY, pinyin)), config.aliasesPinyinBoost), BooleanClause.Occur.SHOULD)
        }
        return builder.build()
    }

    private fun fieldDismax(token: String): Query {
        val compact = QueryNormalizer.compact(token)
        val clauses = mutableListOf<Query>(
            BoostQuery(TermQuery(Term(F_TITLE_EXACT, token)), config.titleExactBoost),
            BoostQuery(termOrPrefix(F_TITLE, token), config.titleBoost),
            BoostQuery(termOrPrefix(F_TITLE_PREFIX, token), config.titlePrefixBoost),
            BoostQuery(termOrPrefix(F_ALIASES, token), config.aliasesBoost),
            BoostQuery(termOrPrefix(F_ALIASES_PREFIX, token), config.aliasesPrefixBoost),
            BoostQuery(termOrPrefix(F_ARTIST, token), config.artistBoost),
            BoostQuery(termOrPrefix(F_NOTE_DESIGNERS, token), config.noteDesignersBoost)
        )
        if (compact != token) {
            clauses.add(BoostQuery(termOrPrefix(F_TITLE, compact), config.titleBoost))
            clauses.add(BoostQuery(termOrPrefix(F_ALIASES, compact), config.aliasesBoost))
        }
        return DisjunctionMaxQuery(clauses, 0.1f)
    }

    private fun termOrPrefix(field: String, token: String): Query {
        return if (token.length < config.minGramSize) PrefixQuery(Term(field, token))
        else TermQuery(Term(field, token))
    }

    private fun buildIndex(dir: File, songs: Iterable<Song>, version: Int) {
        dir.mkdirs()
        NIOFSDirectory(dir.toPath()).use { luceneDir ->
            val writerConfig = IndexWriterConfig(analyzer).apply {
                openMode = IndexWriterConfig.OpenMode.CREATE
                similarity = BM25Similarity()
            }
            IndexWriter(luceneDir, writerConfig).use { writer ->
                for (song in songs) writer.addDocument(toDocument(song))
                writer.commit()
            }
        }
        writeMeta(dir, version)
    }

    private fun toDocument(song: Song): Document {
        val title = QueryNormalizer.normalize(song.title)
        val compact = QueryNormalizer.compact(title)
        val artist = QueryNormalizer.normalize(song.artist)
        val doc = Document()
        doc.add(StringField(F_SONG_ID, song.id.toString(), Field.Store.YES))
        doc.add(StringField(F_TITLE_EXACT, title, Field.Store.NO))
        doc.add(TextField(F_TITLE, title, Field.Store.NO))
        if (compact != title) doc.add(TextField(F_TITLE, compact, Field.Store.NO))
        doc.add(TextField(F_TITLE_PREFIX, title, Field.Store.NO))
        doc.add(TextField(F_ARTIST, artist, Field.Store.NO))
        for (alias in song.aliases) {
            val n = QueryNormalizer.normalize(alias)
            if (n.isEmpty()) continue
            if (n.all { it.isDigit() }) doc.add(StringField(F_NUMERIC_ALIAS_EXACT, n, Field.Store.NO))
            doc.add(TextField(F_ALIASES, n, Field.Store.NO))
            doc.add(TextField(F_ALIASES_PREFIX, n, Field.Store.NO))
            val c = QueryNormalizer.compact(n)
            if (c != n) doc.add(TextField(F_ALIASES, c, Field.Store.NO))
        }
        for (designer in song.noteDesigners()) {
            doc.add(TextField(F_NOTE_DESIGNERS, QueryNormalizer.normalize(designer), Field.Store.NO))
        }
        return doc
    }

    private fun openIfValid(version: Int): Boolean {
        val meta = readMeta(indexDir) ?: return false
        if (meta.songDataVersion != version) return false
        if (meta.indexSchemaVersion != INDEX_SCHEMA_VERSION) return false
        if (meta.analyzerVersion != ANALYZER_VERSION) return false
        return try {
            open(indexDir)
            true
        } catch (_: Exception) {
            close()
            false
        }
    }

    private fun open(dir: File) {
        close()
        val luceneDir = NIOFSDirectory(dir.toPath())
        directory = luceneDir
        searcher = openSearcher(luceneDir)
    }

    private fun openSearcher(dir: Directory): IndexSearcher {
        val reader = DirectoryReader.open(dir)
        return IndexSearcher(reader).apply { similarity = BM25Similarity() }
    }

    private fun writeMeta(dir: File, version: Int) {
        File(dir, "sc-meta.json").writeText(
            JSONObject()
                .put("songDataVersion", version)
                .put("indexSchemaVersion", INDEX_SCHEMA_VERSION)
                .put("analyzerVersion", ANALYZER_VERSION)
                .toString()
        )
    }

    private fun readMeta(dir: File): IndexMeta? {
        val file = File(dir, "sc-meta.json")
        if (!file.exists()) return null
        return try {
            val obj = JSONObject(file.readText())
            IndexMeta(
                songDataVersion = obj.getInt("songDataVersion"),
                indexSchemaVersion = obj.getInt("indexSchemaVersion"),
                analyzerVersion = obj.getInt("analyzerVersion")
            )
        } catch (_: Exception) {
            null
        }
    }
}
