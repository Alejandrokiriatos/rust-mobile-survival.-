package com.alejandrokiriatos.radarcomercial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class KeywordMatcherTest {
    @Test
    fun recognizesAccentsAndCase() {
        val keywords = listOf(
            RadarKeyword(1, "electrodos", KeywordMatcher.aliasesFor("electrodos"))
        )
        val hit = KeywordMatcher.findMatch("VENDO ELECTRÓDOS PARA SOLDAR", keywords)
        assertNotNull(hit)
        assertEquals("electrodos", hit?.requestedTerm)
    }

    @Test
    fun recognizesCubanSynonymForVarilla() {
        val keywords = listOf(
            RadarKeyword(1, "varilla", KeywordMatcher.aliasesFor("varilla"))
        )
        val hit = KeywordMatcher.findMatch("Tengo cabillas corrugadas disponibles", keywords)
        assertNotNull(hit)
        assertEquals("varilla", hit?.requestedTerm)
    }

    @Test
    fun doesNotMatchPartialWords() {
        val keywords = listOf(
            RadarKeyword(1, "arroz", KeywordMatcher.aliasesFor("arroz"))
        )
        val hit = KeywordMatcher.findMatch("El arrozal está verde", keywords)
        assertEquals(null, hit)
    }
}
