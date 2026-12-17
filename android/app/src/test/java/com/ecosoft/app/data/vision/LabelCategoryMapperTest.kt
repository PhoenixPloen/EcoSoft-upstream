package com.ecosoft.app.data.vision

import com.ecosoft.app.domain.model.DetectedLabel
import com.ecosoft.app.domain.model.spanishVisionLabels
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportCategory
import com.ecosoft.app.domain.model.Severity
import com.ecosoft.app.domain.model.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelCategoryMapperTest {

    private val mapper = LabelCategoryMapper()

    private fun category(
        slug: String,
        stream: String,
        typeWeight: Int,
        name: String = slug,
    ) = ReportCategory(
        id = slug.hashCode(),
        slug = slug,
        name = name,
        description = "",
        examples = emptyList(),
        stream = StreamInfo(code = stream, name = stream, color = "", colorToken = "stream-green"),
        iconKey = "info",
        defaultSeverity = Severity.MEDIUM,
        typeWeight = typeWeight,
        referencePriority = Priority.MEDIUM,
        handlingNote = null,
    )

    private val catalog = listOf(
        category("escombros", "especial", 85),
        category("voluminosos", "especial", 70),
        category("peligrosos", "peligroso", 100),
        category("electronicos", "especial", 90),
        category("sanitarios", "no_aprovechable", 65),
        category("organicos", "organico", 60),
        category("plasticos", "aprovechable", 40),
        category("vidrio", "aprovechable", 35),
        category("metales", "aprovechable", 30),
        category("textiles_madera", "aprovechable", 25),
        category("papel", "aprovechable", 20),
        category("mixtos", "no_aprovechable", 55),
    )

    @Test
    fun `english debris labels suggest escombros`() {
        val result = mapper.suggest(
            listOf(DetectedLabel("Debris", 0.87f), DetectedLabel("Rubble", 0.7f)),
            catalog,
        )
        assertEquals("escombros", result.first().categorySlug)
        assertTrue(result.first().score > 1.5f)
    }

    @Test
    fun `spanish labels are aggregated`() {
        val result = mapper.suggest(
            listOf(DetectedLabel("Botella", 0.8f), DetectedLabel("Botellas de plástico", 0.6f)),
            catalog,
        )
        assertEquals("plasticos", result.first().categorySlug)
        assertEquals(2, result.first().matchedLabels.size)
    }

    @Test
    fun `hazardous match outranks inert on a tie`() {
        // Same confidence for one battery label and one metal label.
        val result = mapper.suggest(
            listOf(DetectedLabel("battery", 0.8f), DetectedLabel("metal", 0.8f)),
            catalog,
        )
        assertEquals("peligrosos", result.first().categorySlug)
        assertEquals("metales", result[1].categorySlug)
    }

    @Test
    fun `battery in the plural is hazardous and known labels appear in Spanish`() {
        val labels = listOf(DetectedLabel("Batteries", 0.9f), DetectedLabel("Unmapped label", 0.8f))
        assertEquals("peligrosos", mapper.suggest(labels, catalog).first().categorySlug)
        assertEquals(listOf(DetectedLabel("Pilas o baterías", 0.9f)), labels.spanishVisionLabels())
    }

    @Test
    fun `unknown labels yield no suggestions`() {
        val result = mapper.suggest(listOf(DetectedLabel("Sky", 0.9f)), catalog)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `returns at most three candidates`() {
        val result = mapper.suggest(
            listOf(
                DetectedLabel("plastic", 0.7f),
                DetectedLabel("glass", 0.7f),
                DetectedLabel("paper", 0.7f),
                DetectedLabel("metal", 0.7f),
            ),
            catalog,
        )
        assertEquals(3, result.size)
    }

    @Test
    fun `empty labels or empty catalog short circuit`() {
        assertTrue(mapper.suggest(emptyList(), catalog).isEmpty())
        assertTrue(mapper.suggest(listOf(DetectedLabel("plastic", 0.9f)), emptyList()).isEmpty())
    }

    @Test
    fun `plural spanish tokens match dictionary`() {
        val result = mapper.suggest(listOf(DetectedLabel("Pañales usados", 0.9f)), catalog)
        assertEquals("sanitarios", result.first().categorySlug)
    }
}
