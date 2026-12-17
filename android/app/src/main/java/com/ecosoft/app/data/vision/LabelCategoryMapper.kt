package com.ecosoft.app.data.vision

import com.ecosoft.app.domain.model.CategorySuggestion
import com.ecosoft.app.domain.model.DetectedLabel
import com.ecosoft.app.domain.model.ReportCategory

/**
 * Maps on-device ML Kit labels to operational categories (D4-T3).
 *
 * Pure Kotlin on purpose: the dictionary, aggregation and tie-break are unit
 * tested without Android. The stream is always read from the catalog, never
 * hardcoded here.
 */
class LabelCategoryMapper(
    private val dictionary: Map<String, List<String>> = DEFAULT_DICTIONARY,
) {
    /**
     * @return up to [maxSuggestions] categories ordered by aggregated score;
     * ties break on the category's `typeWeight` (desc) so a hazardous match
     * outranks an inert one.
     */
    fun suggest(
        labels: List<DetectedLabel>,
        categories: List<ReportCategory>,
        maxSuggestions: Int = 3,
    ): List<CategorySuggestion> {
        if (labels.isEmpty() || categories.isEmpty()) return emptyList()
        val bySlug = categories.associateBy { it.slug }
        val scores = mutableMapOf<String, Float>()
        val matched = mutableMapOf<String, MutableList<String>>()

        for (label in labels) {
            val tokens = tokenize(label.text)
            val slugs = tokens.flatMap { dictionary[it].orEmpty() }.toSet()
            for (slug in slugs) {
                if (slug !in bySlug) continue
                scores[slug] = (scores[slug] ?: 0f) + label.confidence
                matched.getOrPut(slug) { mutableListOf() }.add(label.text)
            }
        }

        return scores.entries
            .map { (slug, score) ->
                CategorySuggestion(
                    categorySlug = slug,
                    score = score,
                    matchedLabels = matched[slug].orEmpty().distinct(),
                )
            }
            .sortedWith(
                compareByDescending<CategorySuggestion> { it.score }
                    .thenByDescending { bySlug[it.categorySlug]?.typeWeight ?: 0 },
            )
            .take(maxSuggestions)
    }

    private fun tokenize(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^a-záéíóúüñ0-9]+"))
            .flatMap { token ->
                // Spanish plurals ("botellas" → "botella") and English plurals.
                buildList {
                    if (token.isBlank()) return@buildList
                    add(token)
                    if (token.length > 4 && token.endsWith("ies")) add(token.dropLast(3) + "y")
                    if (token.length > 4 && token.endsWith("es")) add(token.dropLast(2))
                    if (token.length > 3 && token.endsWith("s")) add(token.dropLast(1))
                }
            }
            .distinct()

    companion object {
        /** ES/EN keyword dictionary from the D4 plan, keys are singular tokens. */
        val DEFAULT_DICTIONARY: Map<String, List<String>> = buildMap {
            fun put(vararg keys: String, slug: String) {
                keys.forEach { key -> put(key, (get(key).orEmpty() + slug).distinct()) }
            }
            put("debris", "rubble", "escombro", "escombros", "construccion", "construction", "concrete", "hormigon", "cemento", "brick", "ladrillo", slug = "escombros")
            put("tire", "neumatico", "llanta", "furniture", "mueble", "mattress", "colchon", "couch", "sofa", "chair", "silla", "bulky", "voluminoso", slug = "voluminosos")
            put("battery", "bateria", "batería", "pila", "syringe", "jeringa", "chemical", "quimico", "paint", "pintura", "aerosol", "medical", "medicina", "pesticide", "plaguicida", "lamp", "lampara", slug = "peligrosos")
            put("electronics", "electronico", "computer", "computadora", "ordenador", "phone", "telefono", "television", "televisor", "cable", slug = "electronicos")
            put("diaper", "panal", "pañal", "sanitary", "sanitario", "cigarette", "colilla", "mask", "mascarilla", "glove", "guante", slug = "sanitarios")
            put("food", "comida", "organic", "organico", "vegetable", "verdura", "fruit", "fruta", "leaf", "hoja", "branch", "rama", "poda", slug = "organicos")
            put("plastic", "plastico", "bottle", "botella", "bag", "bolsa", "packaging", "envase", "empaque", slug = "plasticos")
            put("glass", "vidrio", "jar", "frasco", slug = "vidrio")
            put("can", "lata", "tin", "aluminium", "aluminio", "metal", "wire", "alambre", "scrap", "chatarra", slug = "metales")
            put("textile", "textil", "fabric", "tela", "clothing", "ropa", "wood", "madera", "leather", "cuero", slug = "textiles_madera")
            put("paper", "papel", "cardboard", "carton", "newspaper", "periodico", slug = "papel")
            put("garbage", "basura", "waste", "residuo", "trash", "litter", "dump", "vertedero", "mixto", slug = "mixtos")
        }
    }
}
