// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.gigaam

import helium314.keyboard.gigaam.GigaamDictation.Transcript
import kotlin.test.Test
import kotlin.test.assertEquals

class GigaamDictationTest {
    @Test fun `failed rest keeps the pieces recognized while recording`() {
        assertEquals(
            Transcript("Привет! Как дела", "decoder failed"),
            GigaamDictation.combine(listOf("Привет!", "Как дела"), "GigaAM error: decoder failed"),
        )
    }

    @Test fun `failed rest without pieces is an error without text`() {
        assertEquals(Transcript("", "no model"), GigaamDictation.combine(emptyList(), "GigaAM error: no model"))
    }

    @Test fun `rest continues the sentence of the last piece`() {
        assertEquals(
            Transcript("Сегодня я проверяю новую клавиатуру."),
            GigaamDictation.combine(listOf("Сегодня я проверяю"), "Новую клавиатуру."),
        )
    }

    @Test fun `acronym keeps its capitals`() {
        assertEquals(Transcript("Я учусь в МГУ."), GigaamDictation.combine(listOf("Я учусь в"), "МГУ."))
    }

    @Test fun `empty rest leaves the pieces`() {
        assertEquals(Transcript("Привет."), GigaamDictation.combine(listOf("Привет."), ""))
    }
}
