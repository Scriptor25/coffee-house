package dev.scriptor.search

import dev.scriptor.model.movie.Movie
import dev.scriptor.model.other.Other
import dev.scriptor.model.show.Episode
import dev.scriptor.model.show.Season
import dev.scriptor.model.show.Show
import dev.scriptor.sharedDb
import org.apache.lucene.analysis.miscellaneous.PerFieldAnalyzerWrapper
import org.apache.lucene.analysis.standard.StandardAnalyzer
import org.apache.lucene.document.Document
import org.apache.lucene.document.Field
import org.apache.lucene.document.StringField
import org.apache.lucene.document.TextField
import org.apache.lucene.index.DirectoryReader
import org.apache.lucene.index.IndexWriter
import org.apache.lucene.index.IndexWriterConfig
import org.apache.lucene.index.Term
import org.apache.lucene.queryparser.classic.MultiFieldQueryParser
import org.apache.lucene.queryparser.classic.QueryParser
import org.apache.lucene.search.*
import org.apache.lucene.store.FSDirectory
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.uuid.Uuid

enum class MediaType {
    MOVIE,
    SHOW,
    SEASON,
    EPISODE,
    OTHER,
}

data class SearchEntry(
    val id: Uuid,
    val type: MediaType,
    val title: String,
    val parentTitle: String?,
    val description: String?,
    val path: Path,
)

data class SearchHit(
    val id: Uuid,
    val type: MediaType,
    val title: String,
    val parentTitle: String?,
)

class SearchIndex(path: Path) : AutoCloseable {

    private val analyzer = PerFieldAnalyzerWrapper(
        StandardAnalyzer(),
        mapOf(
            "title_substring" to SubstringAnalyzer(),
            "parent_title_substring" to SubstringAnalyzer(),
            "description_substring" to SubstringAnalyzer(),
        ),
    )

    private val directory: FSDirectory

    init {
        path.createDirectories()
        directory = FSDirectory.open(path)
    }

    fun rebuild() {
        val entries = sharedDb {
            buildList {
                for (movie in Movie.all()) {
                    add(
                        SearchEntry(
                            id = movie.id.value,
                            type = MediaType.MOVIE,
                            title = movie.title,
                            parentTitle = null,
                            description = movie.description,
                            path = movie.path,
                        )
                    )
                }

                for (show in Show.all()) {
                    add(
                        SearchEntry(
                            id = show.id.value,
                            type = MediaType.SHOW,
                            title = show.title,
                            parentTitle = null,
                            description = show.description,
                            path = show.path,
                        )
                    )
                }

                for (season in Season.all()) {
                    add(
                        SearchEntry(
                            id = season.id.value,
                            type = MediaType.SEASON,
                            title = season.title,
                            parentTitle = season.show.title,
                            description = season.description,
                            path = season.path,
                        )
                    )
                }

                for (episode in Episode.all()) {
                    add(
                        SearchEntry(
                            id = episode.id.value,
                            type = MediaType.EPISODE,
                            title = episode.title,
                            parentTitle = episode.season.show.title,
                            description = episode.description,
                            path = episode.path,
                        )
                    )
                }

                for (other in Other.all()) {
                    add(
                        SearchEntry(
                            id = other.id.value,
                            type = MediaType.OTHER,
                            title = other.title,
                            parentTitle = null,
                            description = null,
                            path = other.path,
                        )
                    )
                }
            }
        }

        val config = IndexWriterConfig(analyzer).apply {
            openMode = IndexWriterConfig.OpenMode.CREATE
        }

        IndexWriter(directory, config).use { writer ->
            for (entry in entries) {
                writer.addDocument(entry.toDocument())
            }
        }
    }

    fun search(
        text: String,
        type: MediaType? = null,
        limit: Int = Int.MAX_VALUE,
    ): List<SearchHit> {
        if (text.isBlank() || limit <= 0)
            return emptyList()

        val fields = arrayOf(
            "title",
            "parent_title",
            "description",
            "path",
        )
        val boosts = mapOf(
            "title" to 8.0f,
            "parent_title" to 4.0f,
            "description" to 2.0f,
            "path" to 1.0f,
        )

        val parser = MultiFieldQueryParser(fields, analyzer, boosts).apply {
            defaultOperator = QueryParser.Operator.AND
        }

        val normalQuery = parser.parse(QueryParser.escape(text))
        val titleSubstringQuery = buildSubstringQuery("title_substring", text)
        val parentTitleSubstringQuery = buildSubstringQuery("parent_title_substring", text)
        val descriptionSubstringQuery = buildSubstringQuery("description_substring", text)
        val fuzzyQuery = buildFuzzyQuery(text, boosts)

        val textQuery = BooleanQuery.Builder()
            .add(
                normalQuery,
                BooleanClause.Occur.SHOULD,
            )
            .apply {
                titleSubstringQuery?.let {
                    add(
                        it,
                        BooleanClause.Occur.SHOULD,
                    )
                }
                parentTitleSubstringQuery?.let {
                    add(
                        BoostQuery(it, 0.8f),
                        BooleanClause.Occur.SHOULD,
                    )
                }
                descriptionSubstringQuery?.let {
                    add(
                        BoostQuery(it, 0.9f),
                        BooleanClause.Occur.SHOULD,
                    )
                }
                fuzzyQuery?.let {
                    add(
                        BoostQuery(it, 0.5f),
                        BooleanClause.Occur.SHOULD,
                    )
                }
            }
            .setMinimumNumberShouldMatch(1)
            .build()

        val query = BooleanQuery.Builder()
            .add(
                textQuery,
                BooleanClause.Occur.MUST,
            )
            .apply {
                if (type != null) {
                    add(
                        TermQuery(Term("type", type.toString())),
                        BooleanClause.Occur.FILTER,
                    )
                }
            }
            .build()

        if (!DirectoryReader.indexExists(directory))
            return emptyList()

        DirectoryReader.open(directory).use { reader ->
            val searcher = IndexSearcher(reader)
            val topDocs = searcher.search(query, limit)
            val storedFields = searcher.storedFields()

            return topDocs.scoreDocs.map { scoreDoc ->
                val document = storedFields.document(scoreDoc.doc)

                SearchHit(
                    id = Uuid.parse(document.get("id")),
                    type = MediaType.valueOf(document.get("type")),
                    title = document.get("title"),
                    parentTitle = document.get("parent_title"),
                )
            }
        }
    }

    private fun SearchEntry.toDocument(): Document {
        return Document().apply {
            add(StringField("id", id.toString(), Field.Store.YES))
            add(StringField("type", type.toString(), Field.Store.YES))

            add(TextField("title", title, Field.Store.YES))
            add(TextField("title_substring", title, Field.Store.NO))

            parentTitle?.let {
                add(TextField("parent_title", it, Field.Store.YES))
                add(TextField("parent_title_substring", it, Field.Store.NO))
            }

            description?.let {
                add(TextField("description", it, Field.Store.NO))
                add(TextField("description_substring", it, Field.Store.NO))
            }

            add(TextField("path", path.toString(), Field.Store.NO))
        }
    }

    private fun buildSubstringQuery(field: String, text: String): Query? {
        val tokens = text
            .lowercase()
            .split("""[^\p{L}\p{N}]+""".toRegex())
            .filter { it.length >= 3 }
            .distinct()

        if (tokens.isEmpty())
            return null

        val builder = BooleanQuery.Builder()

        for (token in tokens) {
            val tokenBuilder = BooleanQuery.Builder()

            for (size in 3..token.length) {
                val subtokenBuilder = BooleanQuery.Builder()

                for (start in 0..token.length - size) {
                    val gram = token.substring(start, start + size)

                    subtokenBuilder.add(
                        TermQuery(Term(field, gram)),
                        BooleanClause.Occur.MUST,
                    )
                }

                tokenBuilder.add(
                    subtokenBuilder.build(),
                    BooleanClause.Occur.MUST,
                )
            }

            builder.add(
                tokenBuilder.build(),
                BooleanClause.Occur.MUST,
            )
        }

        return builder.build()
    }

    private fun buildFuzzyQuery(text: String, boosts: Map<String, Float>): Query? {
        val tokens = text
            .lowercase()
            .split("""[^\p{L}\p{N}]+""".toRegex())
            .filter { it.length >= 4 }
            .distinct()

        if (tokens.isEmpty())
            return null

        val builder = BooleanQuery.Builder()

        for (token in tokens) {
            val tokenBuilder = BooleanQuery.Builder()

            val maxEdits = when {
                token.length >= 6 -> 2
                else -> 1
            }

            for ((field, boost) in boosts) {
                val fuzzy = FuzzyQuery(
                    Term(field, token),
                    maxEdits,
                    1,
                    50,
                    true,
                )

                tokenBuilder.add(
                    BoostQuery(fuzzy, boost),
                    BooleanClause.Occur.SHOULD,
                )
            }

            tokenBuilder.setMinimumNumberShouldMatch(1)

            builder.add(
                tokenBuilder.build(),
                BooleanClause.Occur.MUST,
            )
        }

        return builder.build()
    }

    override fun close() {
        directory.close()
        analyzer.close()
    }
}
