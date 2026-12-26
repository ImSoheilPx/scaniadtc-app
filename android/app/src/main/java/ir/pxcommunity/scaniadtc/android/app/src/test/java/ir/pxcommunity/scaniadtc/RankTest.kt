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
}
