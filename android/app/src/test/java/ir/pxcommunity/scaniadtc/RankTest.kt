package ir.pxcommunity.scaniadtc

import org.junit.Assert.*
import org.junit.Test

class RankTest {
    @Test fun normalizesPersianAndArabicInput() {
        assertEquals("ems 49516", normalize("EMS ۴٩۵۱۶"))
        assertEquals("گیربکس",normalize("گيربكس"))
    }

    @Test fun usesLearnedWeightsAndAvoidsUnrelatedResults() {
        val pump = Entry("1","ems","EMS","49516","Fuel pump")
        val model = Model(1,"v",mapOf("fuel" to 3.0),mapOf("ems" to mapOf("fuel" to 2.0)))
        val terms = listOf("سوخت")
        val forms = listOf(synonyms.getValue("سوخت"))
        assertTrue(relevance(pump,"fuel pump",terms,forms,model)>3)
        assertEquals(0.0,relevance(pump,"brakes",terms,forms,model),0.0)
    }

    @Test fun exactCodeAndCoverage(){
        val e=Entry("1","ems","EMS","42","Fuel pressure")
        val m=Model(1,"v",emptyMap(),emptyMap())
        val q=listOf("سوخت","فشار")
        val groups=q.map{synonyms.getValue(it)}
        val full=rank(e,"fuel pressure low",q,groups,m,true)
        assertEquals(q,full.evidence)
        assertTrue(full.personalized(setOf("فشار")).score>full.score)
        assertEquals(full,full.personalized(setOf("brake")))
        assertEquals(0.0,Match(0.0).personalized(setOf("fuel")).score,0.0)
        assertTrue(full.score>rank(e,"fuel",q,groups,m).score)
        assertEquals(0.0,rank(e,"fuel",q,groups,m,true).score,0.0)
        val code=listOf("42")
        assertTrue(rank(e,"",code,listOf(code),m).score>rank(e.copy(code="142"),"",code,listOf(code),m).score)
        assertEquals(0.0,rank(e,"oil",listOf("il"),listOf(listOf("il")),m).score,0.0)
    }
}
