package devtests.artpicktest

import com.tttt.subtitler.ArtPick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (v2410) جدول قرار اختيار الغلاف: التطبيع والقبول/الرفض */
class ArtPickTest {
    @Test fun norm_removes_brackets_noise_and_sites() {
        assertEquals("habibi", ArtPick.norm("Habibi (Official Audio)"))
        assertEquals("habibi", ArtPick.norm("Habibi [128kbps] - www.site.com"))
        assertEquals("el basha", ArtPick.norm("El-Basha  feat. Someone"))
    }

    @Test fun norm_unifies_arabic_forms() {
        assertEquals("احمد", ArtPick.norm("أحمد"))
        assertEquals("مصطفي", ArtPick.norm("مصطفى"))
        assertEquals("اغنيه", ArtPick.norm("أغنية"))
    }

    @Test fun same_rejects_a_short_name_inside_a_long_one() {
        assertFalse(ArtPick.same("Ya", "Ya Lail Ya Lail Ya Lail"))
        assertTrue(ArtPick.same("Habibi", "habibi"))
        assertTrue(ArtPick.same("Habibi (Remix)", "Habibi"))
    }

    @Test fun accept_needs_title_and_artist() {
        assertTrue(ArtPick.accept("Habibi", "Amr Diab", "Habibi", "Amr Diab"))
        assertFalse(ArtPick.accept("Habibi", "Amr Diab", "Habibi", "Someone Else"))
        assertFalse(ArtPick.accept("Habibi", "Amr Diab", "Habibi Ya Nour", "Amr Diab"))
    }

    @Test fun accept_allows_unknown_artist() {
        assertTrue(ArtPick.accept("Habibi", "", "Habibi", "Any Artist"))
    }
}
