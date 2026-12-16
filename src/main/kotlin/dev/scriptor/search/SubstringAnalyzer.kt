package dev.scriptor.search

import org.apache.lucene.analysis.Analyzer
import org.apache.lucene.analysis.LowerCaseFilter
import org.apache.lucene.analysis.ngram.NGramTokenFilter
import org.apache.lucene.analysis.standard.StandardTokenizer

class SubstringAnalyzer : Analyzer() {

    override fun createComponents(fieldName: String): TokenStreamComponents {
        val tokenizer = StandardTokenizer()
        val lowercase = LowerCaseFilter(tokenizer)
        val ngrams = NGramTokenFilter(lowercase, 3, 64, true)

        return TokenStreamComponents(tokenizer, ngrams)
    }
}
