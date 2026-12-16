package com.alejandrokiriatos.radarcomercial

import java.text.Normalizer
import java.util.Locale

data class KeywordHit(val requestedTerm: String, val detectedPhrase: String)
data class RadarKeyword(val id: Long, val term: String, val aliases: List<String>)

object KeywordMatcher {
    private val synonymSets = listOf(
        listOf("varilla", "varillas", "varilla corrugada", "varillas corrugadas",
            "cabilla", "cabillas", "hierro corrugado", "acero corrugado",
            "barra de acero", "barras de acero"),
        listOf("electrodo", "electrodos", "electrodo para soldar", "electrodos para soldar",
            "electrodo revestido", "electrodos revestidos", "soldadura"),
        listOf("chocolate", "chocolates", "cacao", "cocoa", "chocolate en polvo"),
        listOf("cemento", "cemento gris", "cemento blanco", "saco de cemento",
            "sacos de cemento", "bolsa de cemento", "bolsas de cemento"),
        listOf("arroz", "arroz importado", "arroz criollo", "saco de arroz", "sacos de arroz")
    )

    fun normalize(value: String): String {
        val noAccents = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return noAccents.replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex("\\s+"), " ")
    }

    fun aliasesFor(term: String, customAliases: List<String> = emptyList()): List<String> {
        val normalized = normalize(term)
        val related = synonymSets.firstOrNull { set ->
            set.any { alias -> normalized == alias || normalized.contains(alias) || alias.contains(normalized) }
        }.orEmpty()
        val automaticForms = when {
            normalized.endsWith("s") -> listOf(normalized.dropLast(1))
            normalized.isNotBlank() -> listOf(normalized + "s")
            else -> emptyList()
        }
        return (listOf(normalized) + related + automaticForms + customAliases.map(::normalize))
            .filter { it.isNotBlank() }.distinct()
    }

    fun findMatch(text: String, keywords: List<RadarKeyword>): KeywordHit? {
        val normalizedText = " " + normalize(text) + " "
        return keywords.flatMap { keyword ->
            keyword.aliases.map { alias -> keyword.term to normalize(alias) }
        }.filter { (_, alias) ->
            alias.isNotBlank() && normalizedText.contains(" " + alias + " ")
        }.maxByOrNull { (_, alias) -> alias.length }
            ?.let { (term, alias) -> KeywordHit(term, alias) }
    }
}
